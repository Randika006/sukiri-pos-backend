<#
Creates the key that encrypts backups. Run it once, as the Windows user that makes the backups.
The private half is needed to restore. It is saved only in a file, protected by a password that you choose. Windows keeps
just the public half, which can make backups but not read them. Keep the file and its password away from this computer:
without them nobody can read a backup.
#>
param([Parameter(Mandatory)][string]$KeyFile, [securestring]$Password)
$ErrorActionPreference = 'Stop'

if (Test-Path $KeyFile) { throw "$KeyFile already exists." }
if (-not $Password) { $Password = Read-Host 'Choose a password for the key file' -AsSecureString }
$certificate = New-SelfSignedCertificate -Subject 'CN=Sukiri POS backup' -Type DocumentEncryptionCert `
    -KeyUsage KeyEncipherment, DataEncipherment -KeyLength 3072 -CertStoreLocation Cert:\CurrentUser\My `
    -KeyExportPolicy Exportable -NotAfter (Get-Date).AddYears(10)
$public = Join-Path ([IO.Path]::GetTempPath()) "$([guid]::NewGuid()).cer"
try {
    Export-PfxCertificate -Cert $certificate -FilePath $KeyFile -Password $Password | Out-Null
    # The file will be the only copy, so prove that it opens and holds the key.
    $copy = New-Object Security.Cryptography.X509Certificates.X509Certificate2 ((Resolve-Path $KeyFile).ProviderPath, $Password)
    $complete = $copy.HasPrivateKey -and $copy.Thumbprint -eq $certificate.Thumbprint
    $copy.Dispose()
    if (-not $complete) { throw "$KeyFile does not hold the key." }
    Export-Certificate -Cert $certificate -FilePath $public | Out-Null
}
finally {
    Remove-Item "Cert:\CurrentUser\My\$($certificate.Thumbprint)" -DeleteKey
}
try { Import-Certificate -FilePath $public -CertStoreLocation Cert:\CurrentUser\My | Out-Null }
finally { Remove-Item $public }
if ((Get-Item "Cert:\CurrentUser\My\$($certificate.Thumbprint)").HasPrivateKey) {
    throw 'The private half is still on this computer. Delete the certificate "Sukiri POS backup" and try again.'
}
Write-Host "The key is ready. Its thumbprint is $($certificate.Thumbprint)"
Write-Host "Move $KeyFile to a safe place away from this computer."
