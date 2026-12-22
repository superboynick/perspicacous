# Package an optional second launcher beside an unmodified Windows player.
# Example: .\workshop\Add-Workshop.ps1 -Player release\CUTLINE -Jar build\libs\workshop-1.0.0.jar -Output release\Workshop
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Player,
    [Parameter(Mandatory)][string]$Jar,
    [Parameter(Mandatory)][string]$Output
)

& (Join-Path $PSScriptRoot '..\tools\Add-Mode.ps1') -Mode Workshop @PSBoundParameters
