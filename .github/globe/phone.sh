set -x
mkdir -p out avd; exec > >(tee out/setup.txt) 2>&1
export ANDROID_AVD_HOME="$PWD/avd" PATH="$PATH:$ANDROID_HOME/platform-tools"
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
T="$ANDROID_HOME/cmdline-tools/latest/bin"
I="system-images;android-34;default;x86_64"
(yes || true) | "$T/sdkmanager" emulator platform-tools "build-tools;35.0.0" "$I" > /dev/null
echo no | "$T/avdmanager" create avd -n phone -k "$I" -d pixel_6 > /dev/null
echo "disk.dataPartition.size=6G" >> avd/phone.avd/config.ini
nohup "$ANDROID_HOME/emulator/emulator" -avd phone -no-window -no-audio -no-boot-anim -no-snapshot -memory 6144 -cores 4 -gpu swiftshader_indirect > out/emulator.log 2>&1 &
timeout 400 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'; sleep 5
adb root; sleep 4; adb wait-for-device
keytool -genkeypair -keystore t.p12 -storetype PKCS12 -storepass throwaway -alias t -keyalg RSA -keysize 2048 -dname CN=test -validity 30 2> /dev/null
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks t.p12 --ks-pass pass:throwaway --out signed.apk unsigned.apk
adb install --no-incremental -r signed.apk
adb shell 'settings put global hide_error_dialogs 1; settings put global auto_time 0; settings put global auto_time_zone 0; cmd alarm set-timezone Asia/Kolkata; setprop persist.sys.timezone Asia/Kolkata; wm size 1080x2400; wm density 420; uptime; date'
