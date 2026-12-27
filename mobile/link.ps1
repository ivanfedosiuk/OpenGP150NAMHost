. ./mobile/env.ps1
$objects=(Get-ChildItem mobile/obj/*.o).FullName
& $cc @opts -shared -static-libstdc++ "-Wl,-z,max-page-size=16384" "-Wl,--no-undefined" "-Wl,--strip-all" mobile/audio.cpp @objects -o mobile/lib/arm64-v8a/libgp.so

