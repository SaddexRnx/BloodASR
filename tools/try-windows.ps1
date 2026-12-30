# try-windows.ps1 PROGRAM RECORDING LANGUAGE WORDS : starts the app on a recording and waits until it is written down.
# With -have FOLDER the languages and the settings already in it are used, to try the choice by listening.
param([string]$program, [string]$recording, [string]$language, [string]$words, [string]$have)
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing, System.Windows.Forms

function Take-Picture([string]$name) {
    $all = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
    $picture = New-Object System.Drawing.Bitmap $all.Width, $all.Height
    [System.Drawing.Graphics]::FromImage($picture).CopyFromScreen(0, 0, 0, 0, $picture.Size)
    $picture.Save("$pwd\$name.png")
}

$folder = if ($have) { (Resolve-Path $have).Path } else { Join-Path $env:TEMP ("asr-" + [guid]::NewGuid()) }
if (-not $have) {
    New-Item -ItemType Directory $folder | Out-Null
    Set-Content "$folder\settings.txt" "language=$language`nkeys=0" -Encoding ascii
}
$env:BLOODASR_FOLDER = $folder.Replace("\", "/")
$app = Start-Process (Resolve-Path $program) -ArgumentList ('"' + (Resolve-Path $recording) + '"') -PassThru
$note = $null
foreach ($i in 1..240) {
    Start-Sleep -Milliseconds 500
    if ($i -eq 6) { Take-Picture "$language-start" }
    if ($app.HasExited) { throw "The app ended with code $($app.ExitCode)" }
    $note = Get-ChildItem "$folder\notes\*.txt" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($note) { break }
}
Start-Sleep 2
Take-Picture $language
$app.Refresh()
"Private memory now: {0:N1} MB, working set: {1:N1} MB, most: {2:N1} MB" -f ($app.PrivateMemorySize64 / 1MB), ($app.WorkingSet64 / 1MB), ($app.PeakWorkingSet64 / 1MB)
if (-not $note) { throw "Nothing was written" }
$lines = Get-Content $note.FullName -Encoding utf8
"{0} s of sound in {1} ms" -f $lines[4], $lines[5]
$text = (($lines | Select-Object -Skip 8 | ForEach-Object { ($_ -split "`t")[2] }) -join " ").Trim()
$text

# a look at the settings
Add-Type -Namespace User -Name Mouse -MemberDefinition @"
[DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
[DllImport("user32.dll")] public static extern void mouse_event(uint flags, int x, int y, uint data, UIntPtr extra);
[DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr w, out System.Drawing.Rectangle r);
"@ -ReferencedAssemblies System.Drawing.Primitives, System.Drawing
$r = New-Object System.Drawing.Rectangle
[User.Mouse]::GetWindowRect($app.MainWindowHandle, [ref]$r) | Out-Null
[User.Mouse]::SetCursorPos($r.X + 80, $r.Height - 28) | Out-Null # a RECT holds edges: "Height" is the lower one
[User.Mouse]::mouse_event(2, 0, 0, 0, [UIntPtr]::Zero)
[User.Mouse]::mouse_event(4, 0, 0, 0, [UIntPtr]::Zero)
Start-Sleep 1
Take-Picture "$language-settings"
Stop-Process $app
if (-not $text.Contains($words)) { throw "The words are wrong" }
