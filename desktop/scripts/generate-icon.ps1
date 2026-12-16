# Generates the original AstraDeck Companion app icon.
# Requires Windows PowerShell with System.Drawing; no third-party assets.
Add-Type -AssemblyName System.Drawing

$size = 1024
$bmp = [System.Drawing.Bitmap]::new($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
$g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
$g.Clear([System.Drawing.Color]::Transparent)

function New-RoundedRectPath([float]$x, [float]$y, [float]$w, [float]$h, [float]$r) {
  $path = [System.Drawing.Drawing2D.GraphicsPath]::new()
  $d = $r * 2
  $path.AddArc($x, $y, $d, $d, 180, 90)
  $path.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
  $path.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
  $path.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
  $path.CloseFigure()
  return $path
}

function New-HexPath([float]$cx, [float]$cy, [float]$r) {
  $path = [System.Drawing.Drawing2D.GraphicsPath]::new()
  [System.Drawing.PointF[]]$points = @(
    [System.Drawing.PointF]::new($cx, $cy - $r),
    [System.Drawing.PointF]::new($cx + $r * 0.866, $cy - $r / 2),
    [System.Drawing.PointF]::new($cx + $r * 0.866, $cy + $r / 2),
    [System.Drawing.PointF]::new($cx, $cy + $r),
    [System.Drawing.PointF]::new($cx - $r * 0.866, $cy + $r / 2),
    [System.Drawing.PointF]::new($cx - $r * 0.866, $cy - $r / 2)
  )
  $path.AddPolygon($points)
  $path.CloseFigure()
  return $path
}

# Dark rounded-square body.
$bgPath = New-RoundedRectPath 32 32 960 960 216
$bgBrush = [System.Drawing.Drawing2D.LinearGradientBrush]::new(
  [System.Drawing.PointF]::new(64, 40),
  [System.Drawing.PointF]::new(960, 1000),
  [System.Drawing.ColorTranslator]::FromHtml("#1b2a3d"),
  [System.Drawing.ColorTranslator]::FromHtml("#070b10")
)
$g.FillPath($bgBrush, $bgPath)
$g.SetClip($bgPath)

# Soft cyan bloom in the upper right.
$bloom = [System.Drawing.SolidBrush]::new([System.Drawing.Color]::FromArgb(26, 76, 194, 255))
$g.FillEllipse($bloom, 420, -160, 820, 820)

# Hexagon plate.
$hex = New-HexPath 512 512 306
$hexFill = [System.Drawing.Drawing2D.LinearGradientBrush]::new(
  [System.Drawing.PointF]::new(250, 230),
  [System.Drawing.PointF]::new(774, 794),
  [System.Drawing.Color]::FromArgb(42, 138, 221, 255),
  [System.Drawing.Color]::FromArgb(12, 22, 135, 196)
)
$g.FillPath($hexFill, $hex)

$hexPenBrush = [System.Drawing.Drawing2D.LinearGradientBrush]::new(
  [System.Drawing.PointF]::new(260, 200),
  [System.Drawing.PointF]::new(760, 820),
  [System.Drawing.ColorTranslator]::FromHtml("#8addff"),
  [System.Drawing.ColorTranslator]::FromHtml("#1687c4")
)
$hexPen = [System.Drawing.Pen]::new($hexPenBrush, 40)
$hexPen.LineJoin = [System.Drawing.Drawing2D.LineJoin]::Round
$g.DrawPath($hexPen, $hex)

# Inner AstraDeck mark: a vertical spine with a downward chevron.
$markPen = [System.Drawing.Pen]::new([System.Drawing.ColorTranslator]::FromHtml("#a6e6ff"), 52)
$markPen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
$markPen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
$markPen.LineJoin = [System.Drawing.Drawing2D.LineJoin]::Round
$g.DrawLine($markPen, 512, 356, 512, 664)
$g.DrawLines($markPen, [System.Drawing.PointF[]]@(
  [System.Drawing.PointF]::new(386, 456),
  [System.Drawing.PointF]::new(512, 582),
  [System.Drawing.PointF]::new(638, 456)
))

# A single spark at the upper right of the hexagon.
$sparkBrush = [System.Drawing.SolidBrush]::new([System.Drawing.Color]::FromArgb(220, 166, 230, 255))
$g.FillEllipse($sparkBrush, 690, 254, 26, 26)

$out = Join-Path $PSScriptRoot "..\app-icon.png"
$bmp.Save([System.IO.Path]::GetFullPath($out), [System.Drawing.Imaging.ImageFormat]::Png)

$g.Dispose()
$bmp.Dispose()
Write-Output "Wrote $([System.IO.Path]::GetFullPath($out))"
