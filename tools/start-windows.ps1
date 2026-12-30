# start-windows.ps1 PROGRAM : starts the app as a new person does, and makes sure its window is there.
param([string]$program)
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing, System.Windows.Forms
Remove-Item Env:BLOODASR_FOLDER -ErrorAction SilentlyContinue
$app = Start-Process (Resolve-Path $program) -PassThru
Start-Sleep 6
$app.Refresh()
$all = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
$picture = New-Object System.Drawing.Bitmap $all.Width, $all.Height
[System.Drawing.Graphics]::FromImage($picture).CopyFromScreen(0, 0, 0, 0, $picture.Size)
$picture.Save("$pwd\first.png")
if ($app.HasExited) {
    Get-WinEvent -FilterHashtable @{ LogName = "Application"; StartTime = (Get-Date).AddMinutes(-2) } -ErrorAction SilentlyContinue | Where-Object Message -Match "BloodASR" | Format-List TimeCreated, Id, Message
    throw "The app ended with code $($app.ExitCode)"
}
"Window '{0}' {1}, private memory {2:N1} MB" -f $app.MainWindowTitle, $app.MainWindowHandle, ($app.PrivateMemorySize64 / 1MB)
Get-ChildItem "$env:LOCALAPPDATA\BloodASR" | Format-Table Name
$there = $app.MainWindowHandle -ne 0
Stop-Process $app
if (-not $there) { throw "There is no window" }
