Add-Type -AssemblyName System.Drawing

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

function New-RoundedRectPath {
    param([float]$x, [float]$y, [float]$w, [float]$h, [float]$r)
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $path.AddArc($x, $y, $d, $d, 180, 90)
    $path.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $path.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $path.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $path.CloseFigure()
    return $path
}

function Render-RkBackground {
    param(
        [int]$Size = 1024,
        [string]$Shape = 'Rounded' # 'Rounded', 'Circle', 'FullBleed'
    )

    $bmp = New-Object System.Drawing.Bitmap($Size, $Size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    $g.Clear([System.Drawing.Color]::Transparent)

    $s = [float]$Size
    $bgStart = [System.Drawing.Color]::FromArgb(255, 6, 78, 59)    # Deep Emerald (#064E3B)
    $bgEnd   = [System.Drawing.Color]::FromArgb(255, 16, 163, 108) # Vivid Emerald (#10A36C)
    $glowCol = [System.Drawing.Color]::FromArgb(255, 250, 204, 21) # Vivid Gold (#FACC15)

    $bgBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        [System.Drawing.PointF]::new(0, 0),
        [System.Drawing.PointF]::new($s, $s),
        $bgStart,
        $bgEnd
    )

    $clipPath = $null
    if ($Shape -eq 'Rounded') {
        $clipPath = New-RoundedRectPath -x 0 -y 0 -w $s -h $s -r ($s * 0.21)
        $g.FillPath($bgBrush, $clipPath)
        $g.SetClip($clipPath)
    } elseif ($Shape -eq 'Circle') {
        $clipPath = New-Object System.Drawing.Drawing2D.GraphicsPath
        $clipPath.AddEllipse(0, 0, $s, $s)
        $g.FillPath($bgBrush, $clipPath)
        $g.SetClip($clipPath)
    } else {
        $g.FillRectangle($bgBrush, (New-Object System.Drawing.RectangleF(0, 0, $s, $s)))
    }

    # Subtle warm gold radial glow behind Rk
    $glowPath = New-Object System.Drawing.Drawing2D.GraphicsPath
    $glowPath.AddEllipse([float]($s * 0.12), [float]($s * 0.12), [float]($s * 0.95), [float]($s * 0.95))
    $pgb = New-Object System.Drawing.Drawing2D.PathGradientBrush($glowPath)
    $pgb.CenterPoint = [System.Drawing.PointF]::new([float]($s * 0.68), [float]($s * 0.62))
    $pgb.CenterColor = [System.Drawing.Color]::FromArgb(45, $glowCol.R, $glowCol.G, $glowCol.B)
    $pgb.SurroundColors = [System.Drawing.Color[]]@([System.Drawing.Color]::FromArgb(0, $glowCol.R, $glowCol.G, $glowCol.B))
    $g.FillPath($pgb, $glowPath)
    $pgb.Dispose()
    $glowPath.Dispose()

    # Glossy diagonal sheen (matching ROS family Ri icon)
    $sheenBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(16, 255, 255, 255))
    $sheenPts = [System.Drawing.PointF[]]@(
        [System.Drawing.PointF]::new(0, 0),
        [System.Drawing.PointF]::new([float]($s * 0.58), 0),
        [System.Drawing.PointF]::new([float]($s * 0.20), $s),
        [System.Drawing.PointF]::new(0, $s)
    )
    $g.FillPolygon($sheenBrush, $sheenPts)
    $sheenBrush.Dispose()

    if ($clipPath -ne $null) {
        $g.ResetClip()
        $borderPen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(50, 255, 255, 255), ($s * 0.014))
        $g.DrawPath($borderPen, $clipPath)
        $borderPen.Dispose()
        $clipPath.Dispose()
    }

    $bgBrush.Dispose()
    $g.Dispose()
    return $bmp
}

function Draw-RkLetters {
    param(
        [System.Drawing.Graphics]$g,
        [float]$Size,
        [float]$ContentScale = 0.92
    )

    $s = $Size
    $state = $g.Save()
    $g.TranslateTransform($s / 2, $s / 2)
    $g.ScaleTransform($ContentScale, $ContentScale)
    $g.TranslateTransform(-$s / 2, -$s / 2)

    $u = $s / 1000.0
    function P([float]$x, [float]$y) { [System.Drawing.PointF]::new([float]($x * $u), [float]($y * $u)) }

    $accentBright = [System.Drawing.Color]::FromArgb(255, 253, 224, 71) # Vivid Gold (#FDE047)
    $accentDeep   = [System.Drawing.Color]::FromArgb(255, 245, 158, 11) # Rich Amber-Gold (#F59E0B)

    $whiteBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
    $accentGrad = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (P 250 350),
        (P 880 780),
        $accentBright,
        $accentDeep
    )
    $deepFoldBrush = New-Object System.Drawing.SolidBrush($accentDeep)
    $shadowBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(80, 0, 0, 0))

    # --- Geometric "R" (left: x 115..515, y 215..785) ---
    # 1. R vertical stem (pure white)
    $rStem = [System.Drawing.PointF[]]@( (P 115 215), (P 225 215), (P 225 785), (P 115 785) )
    $g.FillPolygon($whiteBrush, $rStem)

    # 2. R diagonal leg (flashy gold ribbon)
    $rLeg = [System.Drawing.PointF[]]@( (P 280 505), (P 395 505), (P 515 785), (P 392 785) )
    $g.FillPolygon($accentGrad, $rLeg)

    # 3. Fold shadow under R bowl
    $rFold = [System.Drawing.PointF[]]@( (P 280 505), (P 395 505), (P 425 575), (P 310 575) )
    $g.FillPolygon($deepFoldBrush, $rFold)

    # 4. R top bowl (pure white)
    $bowlPath = New-Object System.Drawing.Drawing2D.GraphicsPath
    $bowlPath.AddLine((P 205 215), (P 360 215))
    $bowlPath.AddArc((215 * $u), (215 * $u), (285 * $u), (315 * $u), 270, 180)
    $bowlPath.AddLine((P 360 530), (P 205 530))
    $bowlPath.CloseFigure()

    $holePath = New-Object System.Drawing.Drawing2D.GraphicsPath
    $holePath.AddLine((P 225 312), (P 345 312))
    $holePath.AddArc((284 * $u), (312 * $u), (116 * $u), (120 * $u), 270, 180)
    $holePath.AddLine((P 345 432), (P 225 432))
    $holePath.CloseFigure()

    $bowlRegion = New-Object System.Drawing.Region($bowlPath)
    $bowlRegion.Exclude($holePath)
    $g.FillRegion($whiteBrush, $bowlRegion)
    $bowlRegion.Dispose()
    $bowlPath.Dispose()
    $holePath.Dispose()

    # --- Geometric lowercase "k" (right: x 560..895, y 215..785) ---
    # 5. k tall ascender stem (pure white, with angled seam below accent cap)
    $kStem = [System.Drawing.PointF[]]@( (P 560 342), (P 665 302), (P 665 785), (P 560 785) )
    $g.FillPolygon($whiteBrush, $kStem)

    # 6. k upper diagonal arm (flashy gold ribbon)
    $kUpper = [System.Drawing.PointF[]]@( (P 665 510), (P 770 395), (P 885 395), (P 748 568), (P 665 568) )
    $g.FillPolygon($accentGrad, $kUpper)

    # 7. k lower diagonal leg (pure white, sharp chevron kick)
    $kLower = [System.Drawing.PointF[]]@( (P 665 555), (P 762 555), (P 895 785), (P 775 785) )
    $g.FillPolygon($whiteBrush, $kLower)

    # 8. Crisp shadow crease where k lower leg overlaps k upper arm
    $kFold = [System.Drawing.PointF[]]@( (P 665 555), (P 762 555), (P 782 590), (P 685 590) )
    $g.FillPolygon($shadowBrush, $kFold)

    # 9. Flashy gold accent cap at top of k stem (echoes Ri's iconic angled cap)
    $kCap = [System.Drawing.PointF[]]@( (P 560 215), (P 665 215), (P 665 280), (P 560 320) )
    $g.FillPolygon($accentGrad, $kCap)
    $kCapShadow = [System.Drawing.PointF[]]@( (P 560 342), (P 665 302), (P 665 328), (P 560 368) )
    $g.FillPolygon($shadowBrush, $kCapShadow)

    $whiteBrush.Dispose()
    $accentGrad.Dispose()
    $deepFoldBrush.Dispose()
    $shadowBrush.Dispose()
    $g.Restore($state)
}

function Render-RkIcon {
    param(
        [int]$Size = 1024,
        [bool]$WithBackground = $true,
        [string]$Shape = 'Rounded',
        [float]$ContentScale = 0.92
    )

    if ($WithBackground) {
        $bmp = Render-RkBackground -Size $Size -Shape $Shape
    } else {
        $bmp = New-Object System.Drawing.Bitmap($Size, $Size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    }
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    if (-not $WithBackground) {
        $g.Clear([System.Drawing.Color]::Transparent)
    }

    Draw-RkLetters -g $g -Size ([float]$Size) -ContentScale $ContentScale
    $g.Dispose()
    return $bmp
}

function Save-ResizedPng {
    param([System.Drawing.Bitmap]$Source, [int]$Size, [string]$OutPath)
    $dir = Split-Path -Parent $OutPath
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    $dst = New-Object System.Drawing.Bitmap($Size, $Size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($dst)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.DrawImage($Source, 0, 0, $Size, $Size)
    $g.Dispose()
    $dst.Save($OutPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $dst.Dispose()
}

# 1. Master icons (1024px)
$masterRounded   = Render-RkIcon -Size 1024 -WithBackground $true  -Shape 'Rounded'   -ContentScale 0.92
$masterCircle    = Render-RkIcon -Size 1024 -WithBackground $true  -Shape 'Circle'    -ContentScale 0.80
$masterFullBleed = Render-RkIcon -Size 1024 -WithBackground $true  -Shape 'FullBleed' -ContentScale 0.88
$adaptiveBg      = Render-RkBackground -Size 1024 -Shape 'FullBleed'
$adaptiveFg      = Render-RkIcon -Size 1024 -WithBackground $false -Shape 'FullBleed' -ContentScale 0.62

# 2. Preview & Google Play Store 512x512 icon
Save-ResizedPng -Source $masterRounded   -Size 512 -OutPath (Join-Path $root 'assets\icon\ros_kasa_icon.png')
Save-ResizedPng -Source $masterFullBleed -Size 512 -OutPath (Join-Path $root 'assets\store\01_app_icon_512x512.png')

# 3. Android legacy mipmaps (all densities: square rounded + round)
$androidRes = Join-Path $root 'app\src\main\res'
$densities = @{
    'mipmap-mdpi'    = 48
    'mipmap-hdpi'    = 72
    'mipmap-xhdpi'   = 96
    'mipmap-xxhdpi'  = 144
    'mipmap-xxxhdpi' = 192
}
foreach ($entry in $densities.GetEnumerator()) {
    Save-ResizedPng -Source $masterRounded -Size $entry.Value -OutPath (Join-Path $androidRes "$($entry.Key)\ic_launcher.png")
    Save-ResizedPng -Source $masterCircle  -Size $entry.Value -OutPath (Join-Path $androidRes "$($entry.Key)\ic_launcher_round.png")
}

# 4. Android Adaptive Icon (API 26+) with full emerald gradient + glow + sheen background
Save-ResizedPng -Source $adaptiveBg -Size 432 -OutPath (Join-Path $androidRes 'drawable-nodpi\ic_launcher_background.png')
Save-ResizedPng -Source $adaptiveFg -Size 432 -OutPath (Join-Path $androidRes 'drawable-nodpi\ic_launcher_foreground.png')

$anydpiDir = Join-Path $androidRes 'mipmap-anydpi-v26'
New-Item -ItemType Directory -Force -Path $anydpiDir | Out-Null

$adaptiveXml = @'
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
'@
[System.IO.File]::WriteAllText((Join-Path $anydpiDir 'ic_launcher.xml'), $adaptiveXml, (New-Object System.Text.UTF8Encoding($false)))
[System.IO.File]::WriteAllText((Join-Path $anydpiDir 'ic_launcher_round.xml'), $adaptiveXml, (New-Object System.Text.UTF8Encoding($false)))

$masterRounded.Dispose()
$masterCircle.Dispose()
$masterFullBleed.Dispose()
$adaptiveBg.Dispose()
$adaptiveFg.Dispose()

Write-Output 'Generated RosKasa Rk (Emerald + Gold) icons for Android (adaptive + legacy mipmaps) and Google Play Store!'
