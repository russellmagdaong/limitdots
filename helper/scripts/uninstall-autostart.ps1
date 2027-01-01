# Stops and removes the LimitDots helper's autostart task. Leaves %APPDATA%\LimitDotsHelper in place.
$ErrorActionPreference = 'Stop'
$taskName = 'LimitDotsHelper'

$mainJs = (Resolve-Path (Join-Path $PSScriptRoot '..\src\main.js')).Path

if (Get-ScheduledTask -TaskName $taskName -ErrorAction SilentlyContinue) {
  Stop-ScheduledTask -TaskName $taskName -ErrorAction SilentlyContinue
  Unregister-ScheduledTask -TaskName $taskName -Confirm:$false
  Write-Host "Removed '$taskName'."
} else {
  Write-Host "'$taskName' isn't installed."
}

# Stopping the task only ends its hidden console host; end the helper's node process too.
Get-CimInstance Win32_Process -Filter "Name='node.exe'" |
  Where-Object { $_.CommandLine -and $_.CommandLine.Contains($mainJs) } |
  ForEach-Object { Stop-Process -Id $_.ProcessId -Force -Confirm:$false; Write-Host "Stopped helper process $($_.ProcessId)." }
