# Registers the LimitDots helper to start, hidden, every time you sign in to Windows.
# Run from any folder:  pwsh -File helper\scripts\install-autostart.ps1
$ErrorActionPreference = 'Stop'

$taskName = 'LimitDotsHelper'
$mainJs = (Resolve-Path (Join-Path $PSScriptRoot '..\src\main.js')).Path
$helperDir = Split-Path (Split-Path $mainJs)
$node = (Get-Command node.exe -ErrorAction Stop).Source
$conhost = Join-Path $env:WINDIR 'System32\conhost.exe'

$action = New-ScheduledTaskAction -Execute $conhost -Argument "--headless `"$node`" `"$mainJs`"" -WorkingDirectory $helperDir
$trigger = New-ScheduledTaskTrigger -AtLogOn -User "$env:USERDOMAIN\$env:USERNAME"
$settings = New-ScheduledTaskSettingsSet `
  -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 1) `
  -ExecutionTimeLimit ([TimeSpan]::Zero) `
  -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -StartWhenAvailable `
  -MultipleInstances IgnoreNew
$principal = New-ScheduledTaskPrincipal -UserId "$env:USERDOMAIN\$env:USERNAME" -LogonType Interactive -RunLevel Limited

# Re-installing: end any running helper first (stopping the task alone leaves node running).
Stop-ScheduledTask -TaskName $taskName -ErrorAction SilentlyContinue
Get-CimInstance Win32_Process -Filter "Name='node.exe'" |
  Where-Object { $_.CommandLine -and $_.CommandLine.Contains($mainJs) } |
  ForEach-Object { Stop-Process -Id $_.ProcessId -Force -Confirm:$false }

Register-ScheduledTask -TaskName $taskName -Action $action -Trigger $trigger -Settings $settings -Principal $principal `
  -Description 'Publishes AI usage limits from Orca, encrypted, to a private GitHub repo for the LimitDots phone app.' -Force | Out-Null
Start-ScheduledTask -TaskName $taskName

Write-Host "Installed and started '$taskName'."
Write-Host "Node:  $node"
Write-Host "Not set up yet? Run scripts\configure-relay.ps1, then restart this task."
Write-Host "Pairing link: $env:APPDATA\LimitDotsHelper\pairing.txt"
