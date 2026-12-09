# Компиляция wos-serv classpath'ом Eclipse/m2e (без maven). Возвращает 0 при 0 ошибок.
$jars = Get-ChildItem -Path "$env:USERPROFILE\.m2\repository" -Recurse -Filter '*.jar' -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName
$mods = 'wos-hmi','wos-ot','wos-persitence','wos-utiles'
$modCp = foreach ($m in $mods) { $d = "$PSScriptRoot\..\..\$m\target\classes"; if (Test-Path -LiteralPath $d) { $d } }
$cp = ($jars + $modCp) -join ';'
$src = Get-ChildItem -LiteralPath "$PSScriptRoot\..\src\main\java" -Recurse -Filter '*.java' | Select-Object -ExpandProperty FullName
$out = "$PSScriptRoot\..\target\classes"; New-Item -ItemType Directory -Force -Path $out | Out-Null
$arg = "$env:TEMP\wosbot\javac_args.txt"
$lines = New-Object System.Collections.Generic.List[string]
$lines.Add('-encoding'); $lines.Add('UTF-8'); $lines.Add('-cp'); $lines.Add($cp); $lines.Add('-d'); $lines.Add($out)
foreach ($s in $src) { $lines.Add($s) }
[System.IO.File]::WriteAllLines($arg, $lines, [System.Text.UTF8Encoding]::new($false))
$log = "$env:TEMP\wosbot\javac_check.log"; Remove-Item -LiteralPath $log -ErrorAction SilentlyContinue
& javac "@$arg" 2>&1 | Out-File -LiteralPath $log -Encoding UTF8
$errs = @(Select-String -LiteralPath $log -Pattern 'error:' | Where-Object { $_.Line -notmatch 'warning:' }).Count
Write-Output ("TOTAL_ERRORS=" + $errs)
exit [int]($errs -gt 0)