$ErrorActionPreference = "Stop"
Set-Location -Path $PSScriptRoot
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

$javaExe = "java"
$preferred = "D:\tools\JAVA\JDK17\bin\java.exe"
if (Test-Path $preferred) {
    $javaExe = $preferred
}

$jarCandidates = @(
    (Join-Path $PSScriptRoot "release\hengzhi-analytics.jar"),
    (Join-Path $PSScriptRoot "hengzhi-analytics.jar"),
    (Join-Path $PSScriptRoot "target\hengzhi-analytics.jar")
)
$jarFile = $jarCandidates | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $jarFile) {
    Write-Host "未找到 hengzhi-analytics.jar，请先完成打包。"
    exit 1
}

Write-Host "衡知经营分析 正在启动..."
Write-Host "请在浏览器打开 http://127.0.0.1:8083"
& $javaExe "-Dfile.encoding=UTF-8" "-jar" $jarFile
