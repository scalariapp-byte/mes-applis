# Crée la clé de signature privée des applis et la range dans les secrets GitHub.
# À lancer une seule fois, sur ton PC. La clé ne quitte ton PC que vers les secrets de tes dépôts.
$ErrorActionPreference = 'Stop'
$depots = 'mes-applis', 'Youfree', 'Livre.com' | ForEach-Object { "scalariapp-byte/$_" }
$dossier = Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'Cle-applis-MyBlackWhite'
$p12 = Join-Path $dossier 'applis.p12'; $mdpFichier = Join-Path $dossier 'mot-de-passe.txt'

if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { throw 'GitHub CLI manque. Lance : winget install GitHub.cli  puis rouvre PowerShell.' }
$ErrorActionPreference = 'Continue'; gh auth status 2>&1 | Out-Null; $ErrorActionPreference = 'Stop'
if ($LASTEXITCODE -ne 0) { throw 'GitHub CLI n''est pas connecté. Lance : gh auth login' }
$openssl = (Get-Command openssl -ErrorAction SilentlyContinue).Source
if (-not $openssl) { $openssl = "$env:ProgramFiles\Git\mingw64\bin\openssl.exe", "$env:ProgramFiles\Git\usr\bin\openssl.exe" | Where-Object { Test-Path $_ } | Select-Object -First 1 }
if (-not $openssl) { throw 'openssl manque. Lance : winget install Git.Git  puis rouvre PowerShell.' }

if (Test-Path $p12) {
  Write-Host "Une clé existe déjà dans $dossier : je la réutilise."
  $mdp = (Get-Content $mdpFichier -Raw).Trim()
} else {
  New-Item -ItemType Directory $dossier -Force | Out-Null
  $o = New-Object byte[] 24; $r = [Security.Cryptography.RandomNumberGenerator]::Create(); $r.GetBytes($o); $r.Dispose()
  $mdp = -join ($o | ForEach-Object { $_.ToString('x2') })
  $k = Join-Path $dossier 'k.tmp'; $c = Join-Path $dossier 'c.tmp'
  $avant = $ErrorActionPreference; $ErrorActionPreference = 'Continue'   # openssl écrit sa progression sur la sortie d'erreur
  try {
    & $openssl req -x509 -newkey rsa:4096 -sha256 -days 36500 -nodes -keyout $k -out $c -subj '/CN=MyBlackWhite' 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'La création de la clé a échoué.' }
    $env:MDP_CLE = $mdp
    & $openssl pkcs12 -export -inkey $k -in $c -name applis -out $p12 -passout env:MDP_CLE 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) { Remove-Item $p12 -ErrorAction SilentlyContinue; throw 'L''enregistrement de la clé a échoué.' }
  } finally { Remove-Item $k, $c -ErrorAction SilentlyContinue; Remove-Item Env:MDP_CLE -ErrorAction SilentlyContinue; $ErrorActionPreference = $avant }
  Set-Content $mdpFichier $mdp -Encoding ASCII
}

$b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes($p12))
foreach ($d in $depots) {
  gh secret set SIGN_KEYSTORE_BASE64 --repo $d --body $b64
  if ($LASTEXITCODE -ne 0) { throw "Secret refusé pour $d." }
  gh secret set SIGN_PASSWORD --repo $d --body $mdp
  if ($LASTEXITCODE -ne 0) { throw "Secret refusé pour $d." }
  Write-Host "OK : $d" -ForegroundColor Green
}
Write-Host "`nC'est fait. SAUVEGARDE le dossier $dossier (clé USB, disque externe) : sans lui, plus aucune mise à jour possible si les secrets sont perdus." -ForegroundColor Yellow
