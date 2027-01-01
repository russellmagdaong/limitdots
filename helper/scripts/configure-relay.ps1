# Saves the GitHub relay settings the helper needs, then checks that each token can do only what it should.
#   pwsh -File helper\scripts\configure-relay.ps1
# You need two fine-grained tokens for the data repo (GitHub -> Settings -> Developer settings):
#   write token: this repo only, Contents = Read and write   (stays on this PC)
#   read token:  this repo only, Contents = Read-only        (goes to the phone in the pairing link)
$ErrorActionPreference = 'Stop'

$dir = Join-Path $env:APPDATA 'LimitDotsHelper'
$file = Join-Path $dir 'config.json'
New-Item -ItemType Directory -Force $dir | Out-Null
$config = if (Test-Path $file) { Get-Content $file -Raw | ConvertFrom-Json -AsHashtable } else { @{} }

function Read-Secret([string]$prompt) {
  $secure = Read-Host $prompt -AsSecureString
  [System.Net.NetworkCredential]::new('', $secure).Password.Trim()
}

$hint = if ($config.repo) { " [$($config.repo)]" } else { '' }
$repo = Read-Host "Data repo (owner/name)$hint"
if (-not $repo) { $repo = $config.repo }
if ($repo -notmatch '^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$') { throw "'$repo' is not owner/name." }

$writeToken = Read-Secret 'Write token (input hidden)'
$readToken = Read-Secret 'Read-only token (input hidden)'
if (-not $writeToken -or -not $readToken) { throw 'Both tokens are required.' }
if ($writeToken -eq $readToken) { throw 'Use two different tokens: the phone must only get the read-only one.' }

function Invoke-Github([string]$token, [string]$method, [string]$path, $body) {
  $headers = @{ Authorization = "Bearer $token"; Accept = 'application/vnd.github+json'; 'X-GitHub-Api-Version' = '2022-11-28' }
  $args = @{ Uri = "https://api.github.com/repos/$repo$path"; Method = $method; Headers = $headers }
  if ($body) { $args.Body = ($body | ConvertTo-Json); $args.ContentType = 'application/json' }
  try { Invoke-RestMethod @args } catch { $null }
}

# What a token is allowed to do is tested, not read from the API: writing an unreferenced blob is harmless.
function Test-CanWrite([string]$token) {
  [bool](Invoke-Github $token 'POST' '/git/blobs' @{ content = 'limitdots access check'; encoding = 'utf-8' })
}

$info = Invoke-Github $writeToken 'GET' '' $null
if (-not $info) { throw 'The write token cannot open the repo. Check the repo name and that the token is for this repo.' }
if (-not (Test-CanWrite $writeToken)) { throw 'The write token cannot write to the repo. Give it Contents: Read and write.' }
if (-not (Invoke-Github $readToken 'GET' '' $null)) { throw 'The read-only token cannot open the repo. Check that it is for this repo.' }
if (Test-CanWrite $readToken) { throw 'The read-only token CAN write. Make a new one with Contents: Read-only, so a lost phone cannot change anything.' }
if (-not $info.private) { Write-Warning 'The repo is public. The data is encrypted, but a private repo is better.' }

$config.repo = $repo
$config.writeToken = $writeToken
$config.readToken = $readToken
$config | ConvertTo-Json | Set-Content $file -Encoding UTF8
Write-Host "Saved. Both tokens work and the phone's token is read-only."
Write-Host "Restart the helper (re-run install-autostart.ps1) and it will publish; the pairing link is then in $dir\pairing.txt"
