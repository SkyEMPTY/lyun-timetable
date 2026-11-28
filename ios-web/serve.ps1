$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

$port = 8080
Write-Host ""
Write-Host "龙院课表 · iPhone Safari 版" -ForegroundColor Cyan
Write-Host "本机目录：$root"
Write-Host ""
$ips = @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
    Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } |
    Select-Object -ExpandProperty IPAddress -Unique)
if ($ips.Count -eq 0) {
    Write-Host "没有找到局域网 IP；请确认电脑已连 Wi-Fi。" -ForegroundColor Yellow
} else {
    Write-Host "在 iPhone Safari 打开（同一 Wi-Fi）：" -ForegroundColor Green
    foreach ($ip in $ips) { Write-Host "  http://${ip}:${port}/" }
    Write-Host ""
    Write-Host "Safari 底部“分享” → “添加到主屏幕”即可像 App 一样打开。"
}
Write-Host ""
Write-Host "按 Ctrl+C 停止服务。"
Write-Host ""

$python = Get-Command python -ErrorAction SilentlyContinue
if (-not $python) { $python = Get-Command py -ErrorAction SilentlyContinue }
if (-not $python) {
    Write-Host "未找到 Python。请安装 Python 3，或用任意静态文件服务器打开本目录。" -ForegroundColor Red
    exit 1
}
& $python.Source -m http.server $port --bind 0.0.0.0
