$cc="android-ndk-r27d/toolchains/llvm/prebuilt/windows-x86_64/bin/clang++.exe"
$eigen=(Get-ChildItem -Directory eigen-*).Name
$opts=@('--target=aarch64-linux-android28','-std=c++20','-O3','-DNDEBUG','-DNAM_SAMPLE_FLOAT','-DEIGEN_DONT_PARALLELIZE','-fPIC','-fvisibility=hidden','-Inam/NAM','-Inam/Dependencies/nlohmann',"-I$eigen")
