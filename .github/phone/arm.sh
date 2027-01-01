# A phone that also runs programs for ARM phones, to try the FFmpeg real phones get.
set -x; mkdir -p out avd; exec > >(tee out/setup.txt) 2>&1
export ANDROID_AVD_HOME="$PWD/avd" PATH="$PATH:$ANDROID_HOME/platform-tools"; T="$ANDROID_HOME/cmdline-tools/latest/bin"
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules > /dev/null
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm
I="system-images;android-${IMAGE:-34};google_apis;x86_64"
(yes || true) | "$T/sdkmanager" emulator platform-tools "$I" > /dev/null
echo no | "$T/avdmanager" create avd -n phone -k "$I" -d pixel_6 > /dev/null; echo "disk.dataPartition.size=6G" >> avd/phone.avd/config.ini
nohup "$ANDROID_HOME/emulator/emulator" -avd phone -no-window -no-audio -no-boot-anim -no-snapshot -memory 4096 -cores 4 -gpu swiftshader_indirect > out/emulator.log 2>&1 &
timeout 400 adb wait-for-device shell 'while [ "$(getprop sys.boot_completed)" != 1 ]; do sleep 2; done'; adb root; sleep 4; adb wait-for-device
adb shell 'setenforce 0; getprop ro.product.cpu.abilist; getprop ro.dalvik.vm.native.bridge; ls /proc/sys/fs/binfmt_misc; ls -d /system/bin/arm* /system/lib*/arm*'
python3 .github/phone/site.py; nohup python3 .github/phone/server.py > out/server.log 2>&1 &
sleep 2; true
