"""Writes the launch screens: one plain background per app icon, the same as the first page the app then draws.

    python3 tools/icons/splash.py

The colours come from the looks in ui/CookieIcon.kt, by the sums in ui/theme/Look.kt. LooksTest checks that both agree.
"""
import re, colorsys, os
ROOT = os.path.join(os.path.dirname(__file__), '../..')
RES = ROOT + '/app/src/main/res/'
looks = re.findall(r'^    (\w+)\("[^"]+", [\w.]+, [\w.]+, Look\(0xFF(\w{6}), 0xFF\w{6}, Scene\.\w+(?:, 0xFF(\w{6}))?', open(ROOT + '/app/src/main/java/app/cookies/browser/ui/CookieIcon.kt').read(), re.M)
def ground(h, dark):
    r, g, b = (int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)); hue, s, _ = colorsys.rgb_to_hsv(r, g, b)
    dose = s * (1.35 if 38 <= hue * 360 <= 75 else 1); sat, v = ((0.62, 0.135) if dark else (0.115, 0.975))
    return '#%02X%02X%02X' % tuple(int(x * 255 + 0.5) for x in colorsys.hsv_to_rgb(hue, min(1, sat * dose), v))
def styles(kinds):
    out = ''
    for name, accent, tint in looks:
        for kind, parent, dark in kinds: out += f'    <style name="Cookies.Splash.{kind}.{name}" parent="{parent}">\n        <item name="android:windowSplashScreenBackground">{ground(tint or accent, dark)}</item>\n        <item name="android:windowBackground">{ground(tint or accent, dark)}</item>\n    </style>\n'
    return out
HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Written by tools/icons/splash.py. -->\n<resources>\n'
# For Golden, which has the app's plain colours, when the theme follows the phone.
SYSTEM = '    <style name="Cookies.Splash.System" parent="Cookies.Splash.%s" />\n'
open(RES + 'values-v31/splash_looks.xml', 'w').write(HEAD + SYSTEM % 'Light' + styles([('Light', 'Cookies.Splash.Light', False), ('Dark', 'Cookies.Splash.Dark', True), ('System', 'Cookies.Splash.Light', False)]) + '</resources>\n')
open(RES + 'values-night-v31/splash_looks.xml', 'w').write(HEAD + SYSTEM % 'Dark' + styles([('System', 'Cookies.Splash.Dark', True)]) + '</resources>\n')
print(len(looks), 'looks')
