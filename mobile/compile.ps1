. ./mobile/env.ps1
Get-ChildItem nam/NAM -Recurse -Filter *.cpp | Where-Object {$_.FullName -notmatch 'standard'} | ForEach-Object -Parallel {
$base='mobile/obj/'+$_.BaseName
$args2=$using:opts
& $using:cc @args2 -c $_.FullName -o "$base.o" 2> "$base.log"
} -ThrottleLimit 5
Get-Content mobile/obj/*.log | Select-Object -First 12
if ((Get-ChildItem mobile/obj/*.o).Count -ne 15) {throw "Check native compilation logs"}

