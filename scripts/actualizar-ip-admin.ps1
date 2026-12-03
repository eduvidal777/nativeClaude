<#
.SYNOPSIS
  Actualiza tu IP pública (/32) en el Security Group administrativo de AWS
  cuando cambias de Wi-Fi o de PC (Casa <-> DUOC).
.EXAMPLE
  .\actualizar-ip-admin.ps1 -SecurityGroupId sg-0123456789abcdef0 -Region us-east-1
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$SecurityGroupId,
    [string]$Region = "us-east-1",
    [int[]]$Ports = @(22, 15672, 8090)
)

$ErrorActionPreference = "Stop"

$myIp = (Invoke-RestMethod -Uri "https://checkip.amazonaws.com").Trim()
$newCidr = "$myIp/32"
Write-Host "Tu IP pública actual es: $newCidr" -ForegroundColor Cyan

$sgJson = aws ec2 describe-security-groups --region $Region --group-ids $SecurityGroupId | ConvertFrom-Json
$permissions = $sgJson.SecurityGroups[0].IpPermissions

foreach ($port in $Ports) {
    # Revocar reglas /32 anteriores en ese puerto
    $existing = $permissions | Where-Object { $_.FromPort -eq $port -and $_.ToPort -eq $port -and $_.IpProtocol -eq "tcp" }
    if ($existing -and $existing.IpRanges) {
        foreach ($range in $existing.IpRanges) {
            if ($range.CidrIp -ne $newCidr) {
                Write-Host "Revocando regla anterior puerto $port ($($range.CidrIp))..." -ForegroundColor Yellow
                aws ec2 revoke-security-group-ingress --region $Region --group-id $SecurityGroupId --protocol tcp --port $port --cidr $range.CidrIp | Out-Null
            }
        }
    }

    # Autorizar nueva IP /32
    Write-Host "Autorizando puerto $port para $newCidr..." -ForegroundColor Green
    aws ec2 authorize-security-group-ingress --region $Region --group-id $SecurityGroupId --protocol tcp --port $port --cidr $newCidr 2>$null
}

Write-Host "Listo: puertos $($Ports -join ', ') actualizados a $newCidr en $SecurityGroupId." -ForegroundColor Green
