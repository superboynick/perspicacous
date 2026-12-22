[CmdletBinding()]
param(
    [Parameter(Mandatory=$true)][string]$First,
    [Parameter(Mandatory=$true)][string]$Second,
    [string]$Output
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

function Read-DrillRun {
    param([string]$Root)
    $table = [ordered]@{}
    foreach ($row in (Import-Csv -LiteralPath (Join-Path $Root 'Summary.csv'))) {
        $size = $row.Viewport
        if ($size -cnotmatch '^[0-9]{3,4}x[0-9]{3,4}$' -or $table.Contains($size) -or $row.Result -ne 'PASS') {
            throw 'Expected one successful run for each viewport.'
        }
        $images = @{}
        $folder = Join-Path $Root $size
        foreach ($file in (Get-ChildItem -LiteralPath $folder -File -Filter '*.png' -Recurse)) {
            if ($images.ContainsKey($file.Name)) { throw "Duplicate scene at $size" }
            $image = [System.Drawing.Image]::FromFile($file.FullName)
            try {
                if ("$($image.Width)x$($image.Height)" -ne $size) { throw "Wrong PNG dimensions at $size" }
            } finally { $image.Dispose() }
            $images[$file.Name] = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash
        }
        if (!$images.Count -or $images.Count -ne [int]$row.PNG) { throw "Incomplete PNG set at $size" }
        $table[$size] = @{ Data=$row; Images=$images }
    }
    if (!$table.Count) { throw 'The run has no results.' }
    return $table
}

$a = Read-DrillRun $First
$b = Read-DrillRun $Second
if ($a.Count -ne $b.Count) { throw 'The runs cover different viewport sets.' }
$results = foreach ($size in $a.Keys) {
    if (!$b.Contains($size)) { throw "Missing viewport $size" }
    $one = $a[$size].Data
    $two = $b[$size].Data
    if ($one.VersusSHA256 -ne $two.VersusSHA256) { throw 'The runs used different VERSUS files.' }
    $left = $a[$size].Images
    $right = $b[$size].Images
    if ($left.Count -ne $right.Count) { throw "Different numbers of images at $size" }
    $mismatch = 0
    foreach ($name in $left.Keys) {
        if (!$right.ContainsKey($name)) { throw "Missing matching scene at $size" }
        if ($left[$name] -ne $right[$name]) { $mismatch++ }
    }
    [pscustomobject]@{
        Viewport=$size
        JDK_A=$one.JDK
        JDK_B=$two.JDK
        Frames_A=[int]$one.Frames
        Frames_B=[int]$two.Frames
        PNG_A=$left.Count
        PNG_B=$right.Count
        DifferentPNG=$mismatch
        Comparison=if (!$mismatch -and $one.Frames -eq $two.Frames) { 'MATCH' } else { 'REVIEW' }
    }
}
if ($Output) {
    $csv = @{ Encoding='ASCII' }
    if ($PSVersionTable.PSVersion.Major -lt 6) { $csv.NoTypeInformation = $true }
    $results | Export-Csv -LiteralPath $Output @csv
}
$results | Format-Table -AutoSize
