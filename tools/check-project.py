"""Check publishing inputs without a network connection, Android SDK or private key."""
from pathlib import Path
from xml.etree import ElementTree as ET
import hashlib
import re
import ssl
import subprocess
import zipfile

root = Path(__file__).resolve().parents[1]
main = root / "app/src/main"
src = main / "java/app/cookies/browser"
android = "{http://schemas.android.com/apk/res/android}"


def check(condition, problem):
    if not condition:
        raise SystemExit("Check failed — " + problem)


def sha(path):
    return hashlib.sha256((root / path).read_bytes()).hexdigest()


def tracked():
    if (root / ".git").exists():
        names = subprocess.check_output(["git", "ls-files", "-z"], cwd=root).decode().split("\0")
        return [Path(n) for n in names if n]
    return [f.relative_to(root) for f in root.rglob("*") if f.is_file()
            and not set(f.relative_to(root).parts) & {"build", ".gradle", "node_modules", ".idea"}]


for f in tracked():
    check(f.name not in {"keystore.properties", "local.properties", ".env"} and
          not f.name.startswith(("Cookies-Recovery", "Cookies-Encrypted-Backup")) and
          f.suffix.lower() not in {".apk", ".aab", ".jks", ".keystore", ".p12", ".pfx", ".key", ".pem"},
          "Remove the private or generated file " + str(f))
    if f.suffix in {".kt", ".kts", ".java", ".xml", ".py", ".md", ".sh", ".yml"}:
        content = (root / f).read_text()
        check(not re.search(r"-----BEGIN (?:RSA |EC |ENCRYPTED )?PRIVATE KEY-----", content),
              "Key material must stay outside the project")

public = (root / "signing/Cookies.crt").read_text()
pin = (root / "signing/certificate.sha256").read_text().strip()
check(hashlib.sha256(ssl.PEM_cert_to_DER_cert(public)).hexdigest() == pin, "public certificate")
check(pin in (root / "signing/src/main/java/SigningFiles.java").read_text(), "owner tool certificate")
config = (root / "app/build.gradle.kts").read_text()
policy = (src / "updates/UpdatePolicy.java").read_text()
check('applicationId = "io.github.bhasmaasur.cookies.browser"' in config and '"io.github.bhasmaasur.cookies.browser"' in policy, "app ID")
check('"Bhasmaasur/Cookies"' in policy, "release location")
check('signingConfigs.getByName("debug")' not in config, "release signing")
check(sha("gradle/wrapper/gradle-wrapper.jar") == "7d3a4ac4de1c32b59bc6a4eb8ecb8e612ccd0cf1ae1e99f66902da64df296172", "Gradle wrapper")
check(sha("app/src/main/res/raw/ytdlp") == "64dc23fcd1838b1c085d20b4e60c63add7d8847f93348f58f28dc91ddf9a07cf", "bundled media tool")
# FFmpeg as tools/build-ffmpeg.sh made it, and nothing else beside it.
made = dict(reversed(line.split("  ")) for line in (root / "tools/ffmpeg.sha256").read_text().splitlines())
check(made == {str(f.relative_to(main / "jniLibs")): sha(f) for f in (main / "jniLibs").rglob("*") if f.is_file()} and len(made) == 16, "the files of FFmpeg")
ffmpeg = re.search(r"refs/tags/n([0-9.]+)", (root / "tools/build-ffmpeg.sh").read_text()).group(1)
check(f"| FFmpeg and FFprobe | {ffmpeg} |" in (root / "licenses/THIRD_PARTY.md").read_text(), "version of FFmpeg")
with zipfile.ZipFile(main / "res/raw/ytdlp") as engine:
    version = re.search(r"^__version__ = '([0-9.]+)'$", engine.read("yt_dlp/version.py").decode(), re.M).group(1)
check(f'BUNDLED_VERSION = "{version}"' in (src / "downloads/SiteEngine.kt").read_text() and
      f"| yt-dlp | {version} |" in (root / "licenses/THIRD_PARTY.md").read_text(), "version of the bundled media tool")
# The picture has the version in its name: under one name, browsers went on showing the button of the version before.
button = re.search(r'releases/download/v([0-9.]+)/Cookies-([0-9.]+)\.apk"><img src="(docs/images/download-apk-([0-9.]+)\.svg)"[^>]* alt="Download Cookies ([0-9.]+) APK"', (root / "README.md").read_text())
check(button and len(set(button.group(1, 2, 4, 5))) == 1 and (root / button.group(3)).exists() and
      set(re.findall(r"[0-9]+\.[0-9]+\.[0-9]+", (root / button.group(3)).read_text())) == {button.group(1)}, "download button on the project page")
for page in (root / "README.md", *(root / "docs").glob("*.md")):
    for picture in re.findall(r'(?:src|srcset)="([^":]+)"|\]\(([^):]+\.(?:png|jpg|svg|webp))\)', page.read_text()):
        check((page.parent / "".join(picture)).is_file(), f"picture {''.join(picture)} in {page.name}")
with zipfile.ZipFile(root/"gradle/wrapper/gradle-wrapper.jar") as jar:
    check(jar.testzip() is None, "wrapper integrity")
for xml in main.rglob("*.xml"):
    ET.parse(xml)
manifest = ET.parse(main / "AndroidManifest.xml").getroot()
application = manifest.find("application")
check(application.get(android+"allowBackup") == "false", "system backups")
check(ET.parse(main/"res/values/strings.xml").find("string[@name='app_name']").text == "Cookies", "app label")
# (The other one only says what not to start with the app.)
providers = [p for p in application.findall("provider") if p.get(android+"name") != "androidx.startup.InitializationProvider"]
check(len(providers) == 1 and providers[0].get(android+"exported") == "false" and
      providers[0].get(android+"authorities") == "${applicationId}.updates" and
      providers[0].get(android+"grantUriPermissions") == "true", "update provider")
paths = list(ET.parse(main/"res/xml/update_paths.xml").getroot())
check(len(paths) == 1 and paths[0].tag == "cache-path" and paths[0].get("path") == "verified-updates/", "shared path")
# The web engine closes the app when a page it opened unseen is then tapped: see WebViewFactory.loadOnlyWhatIsOpened.
check("SPECULATIVE_LOADING_PRERENDER_ENABLED" not in (src / "browser/WebViewFactory.kt").read_text(), "pages opened before they're tapped")
print("PASS project structure, XML, public identity, update provider and pinned files")
