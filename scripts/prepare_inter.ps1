# Only the hosted runner fetches fonts. Bundle the unmodified OFL with the demo.
$ErrorActionPreference = 'Stop'
if ($env:GITHUB_ACTIONS -ne 'true') { throw 'Use GitHub Actions' }
$zip = Join-Path $env:RUNNER_TEMP 'Inter-4.1.zip'
Invoke-WebRequest -Uri 'https://github.com/rsms/inter/releases/download/v4.1/Inter-4.1.zip' -OutFile $zip
if ((Get-FileHash $zip).Hash -ne '9883fdd4a49d4fb66bd8177ba6625ef9a64aa45899767dde3d36aa425756b11e') {
    throw 'Unexpected Inter 4.1 digest'
}
$dir = New-Item -ItemType Directory -Path 'target/inter' -Force
$archive = [IO.Compression.ZipFile]::OpenRead($zip)
try {
    foreach ($name in 'Regular','Medium','SemiBold','Bold') {
        $entry = $archive.GetEntry("extras/ttf/Inter-$name.ttf")
        [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, (Join-Path $dir $entry.Name), $true)
    }
    $license = $archive.Entries | Where-Object { $_.Name -match '^(license|ofl)(\.txt)?$' } | Select-Object -First 1
    [IO.Compression.ZipFileExtensions]::ExtractToFile($license, (Join-Path $dir 'Inter-OFL.txt'), $true)
} finally {
    $archive.Dispose()
}
