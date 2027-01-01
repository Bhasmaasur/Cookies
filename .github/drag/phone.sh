set -x
mkdir -p out avd; exec > >(tee out/setup.txt) 2>&1
export ANDROID_AVD_HOME="$PWD/avd" PATH="$PATH:$ANDROID_HOME/platform-tools"
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
T="$ANDROID_HOME/cmdline-tools/latest/bin"
I="system-images;android-35;default;x86_64"
(yes || true) | "$T/sdkmanager" emulator platform-tools "build-tools;35.0.0" "$I" > /dev/null
echo no | "$T/avdmanager" create avd -n phone -k "$I" -d pixel_6 > /dev/null
echo "disk.dataPartition.size=8G" >> avd/phone.avd/config.ini
B=https://commondatastorage.googleapis.com/chromium-browser-snapshots/AndroidDesktop_x64/1740027
curl -fsS -o /tmp/c.zip $B/chrome-android-desktop.zip && unzip -q -o /tmp/c.zip 'chrome-android-desktop/apks/SystemWebView.apk' -d /tmp/c && rm /tmp/c.zip
up(){ timeout 400 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'; sleep 5; }
nohup "$ANDROID_HOME/emulator/emulator" -avd phone -no-window -no-audio -no-boot-anim -no-snapshot -writable-system -memory 6144 -cores 4 -gpu swiftshader_indirect > out/emulator.log 2>&1 &
up; adb root; sleep 4; adb wait-for-device
# The phone's own engine is an old one without private tabs: out of its sight, then the other in its place.
adb shell 'setenforce 0; W=$(pm path com.android.webview | sed "s/package://;s#/[^/]*\.apk##"); mkdir -p /data/local/tmp/nothing; mount -o bind /data/local/tmp/nothing $W || nsenter -m/proc/1/ns/mnt mount -o bind /data/local/tmp/nothing $W; setprop sys.boot_completed 0; stop; sleep 3; start'
sleep 8; up; adb shell 'setenforce 0; pm uninstall com.android.webview'
adb install --no-incremental -r -d /tmp/c/chrome-android-desktop/apks/SystemWebView.apk
adb shell 'cmd webviewupdate set-webview-implementation com.android.webview'
keytool -genkeypair -keystore t.p12 -storetype PKCS12 -storepass throwaway -alias t -keyalg RSA -keysize 2048 -dname CN=test -validity 30 2> /dev/null
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks t.p12 --ks-pass pass:throwaway --out signed.apk unsigned.apk
adb install --no-incremental -r signed.apk
adb shell 'dumpsys webviewupdate | grep -i current; settings put global hide_error_dialogs 1; wm size 1080x2400; wm density 440; uptime'
true
