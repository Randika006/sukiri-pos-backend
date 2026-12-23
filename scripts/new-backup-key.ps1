<#
Creates the key that encrypts backups. Run it once, as the Windows user that makes the backups.
The private half is needed to restore. It is saved in a file protected by a password that you choose. Keep that file and
password away from this computer: whoever has only the backups cannot read them, and without the key nobody can.
#>
param([Parameter(Mandatory)][string]$KeyFile, [securestring]$Password)
$ErrorActionPreference = 'Stop'

if (Test-Path $KeyFile) { throw "$KeyFile already exists." }
if (-not $Password) { $Password = Read-Host 'Choose a password for the key file' -AsSecureString }
$certificate = New-SelfSignedCertificate -Subject 'CN=Sukiri POS backup' -Type DocumentEncryptionCert `
    -KeyUsage KeyEncipherment, DataEncipherment -KeyLength 3072 -CertStoreLocation Cert:\CurrentUser\My `
    -KeyExportPolicy Exportable -NotAfter (Get-Date).AddYears(10)
Export-PfxCertificate -Cert $certificate -FilePath $KeyFile -Password $Password | Out-Null
Write-Host "The key is ready. Its thumbprint is $($certificate.Thumbprint)"
Write-Host "Move $KeyFile to a safe place away from this computer."
