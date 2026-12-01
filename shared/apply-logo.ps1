# Aplica a logo dh (assets\dhlogo-ilustrator-branco.png) em todos os pontos de marca.
# A logo é usada exatamente como é: só é reduzida proporcionalmente e posta sobre fundo escuro quando precisa de fundo.
#   - Android: drawable "logo" (splash, pareamento, Sobre) e ícone do app (adaptive icon)
#   - PC: build\icon.ico (ícone do .exe e do instalador). A bandeja e a janela leem o PNG direto.
param(
  [string]$Root = (Split-Path $PSScriptRoot -Parent),   # pasta do projeto (outra só para teste)
  [string]$Src
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = $Root
$src = if ($Src) { $Src } else { Join-Path $root 'assets\dhlogo-ilustrator-branco.png' }
if (-not (Test-Path $src)) { throw "Copie a logo para $src" }
$logo = [Drawing.Image]::FromFile($src)
Write-Output "logo: $($logo.Width)x$($logo.Height)"

function New-Canvas([int]$size, [string]$bg, [double]$fit, [int]$radius) {
  $bmp = New-Object Drawing.Bitmap $size, $size, ([Drawing.Imaging.PixelFormat]::Format32bppArgb)
  $g = [Drawing.Graphics]::FromImage($bmp)
  $g.SmoothingMode = 'AntiAlias'; $g.InterpolationMode = 'HighQualityBicubic'; $g.PixelOffsetMode = 'HighQuality'
  $g.Clear([Drawing.Color]::Transparent)
  if ($bg) {
    $brush = New-Object Drawing.SolidBrush ([Drawing.ColorTranslator]::FromHtml($bg))
    if ($radius -gt 0) {
      $p = New-Object Drawing.Drawing2D.GraphicsPath; $d = $radius * 2; $e = $size - 1
      $p.AddArc(0, 0, $d, $d, 180, 90); $p.AddArc($e - $d, 0, $d, $d, 270, 90)
      $p.AddArc($e - $d, $e - $d, $d, $d, 0, 90); $p.AddArc(0, $e - $d, $d, $d, 90, 90); $p.CloseFigure()
      $g.FillPath($brush, $p)
    } else { $g.FillRectangle($brush, 0, 0, $size, $size) }
  }
  # cabe dentro de (fit × size) mantendo a proporção original
  $box = $size * $fit
  $s = [Math]::Min($box / $logo.Width, $box / $logo.Height)
  $w = $logo.Width * $s; $h = $logo.Height * $s
  $g.DrawImage($logo, [single](($size - $w) / 2), [single](($size - $h) / 2), [single]$w, [single]$h)
  $g.Dispose()
  return $bmp
}

# ---------- Android ----------
$res = Join-Path $root 'android\app\src\main\res'
$nodpi = Join-Path $res 'drawable-nodpi'
New-Item -ItemType Directory -Force $nodpi | Out-Null
Copy-Item $src (Join-Path $nodpi 'logo.png') -Force                       # PNG original, sem mexer
# Ícone adaptativo: 432 px = 108 dp; a área segura é o círculo de 66 dp → logo em ~52% do quadro
$fg = New-Canvas 432 $null 0.52 0
$fg.Save((Join-Path $nodpi 'ic_launcher_logo.png'), [Drawing.Imaging.ImageFormat]::Png); $fg.Dispose()
@'
<?xml version="1.0" encoding="utf-8"?>
<!-- gerado por shared/apply-logo.ps1: logo dh sobre fundo escuro -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/bg" />
    <foreground android:drawable="@drawable/ic_launcher_logo" />
</adaptive-icon>
'@ | Set-Content -Encoding ascii (Join-Path $res 'mipmap-anydpi-v26\ic_launcher.xml')

# ---------- PC: icon.ico com 256/64/48/32/16 ----------
$build = Join-Path $root 'desktop\build'
New-Item -ItemType Directory -Force $build | Out-Null
$sizes = 256, 64, 48, 32, 16
$pngs = foreach ($sz in $sizes) {
  $b = New-Canvas $sz '#0b0b0c' 0.72 ([int]($sz * 0.22))
  $ms = New-Object IO.MemoryStream; $b.Save($ms, [Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
  , $ms.ToArray()
}
$ico = New-Object IO.MemoryStream
$bw = New-Object IO.BinaryWriter $ico
$bw.Write([uint16]0); $bw.Write([uint16]1); $bw.Write([uint16]$sizes.Count)
$offset = 6 + 16 * $sizes.Count
for ($i = 0; $i -lt $sizes.Count; $i++) {
  $sz = $sizes[$i]; $len = $pngs[$i].Length
  $bw.Write([byte]($sz % 256)); $bw.Write([byte]($sz % 256)); $bw.Write([byte]0); $bw.Write([byte]0)
  $bw.Write([uint16]1); $bw.Write([uint16]32); $bw.Write([uint32]$len); $bw.Write([uint32]$offset)
  $offset += $len
}
foreach ($p in $pngs) { $bw.Write($p) }
[IO.File]::WriteAllBytes((Join-Path $build 'icon.ico'), $ico.ToArray())
$logo.Dispose()
Write-Output 'Logo aplicada: Android (logo + ícone) e PC (build\icon.ico).'
