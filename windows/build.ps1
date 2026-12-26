#requires -Version 5.1
param([Parameter(Mandatory)][string]$Apk)
$ErrorActionPreference='Stop'
$Root=Split-Path $PSScriptRoot
$apk=(Resolve-Path -LiteralPath $Apk).Path
if(!$env:GRADLE_USER_HOME){$env:GRADLE_USER_HOME="$HOME\.gradle"}
$fw="$env:windir\Microsoft.NET\Framework64\v4.0.30319"
$tools="$env:ANDROID_HOME\build-tools\35.0.0"
$hash=(Get-FileHash $apk).Hash
$Tool='0.7'
$cert=& "$env:JAVA_HOME\bin\java" -jar "$tools\lib\apksigner.jar" verify --print-certs-pem $apk
if($LASTEXITCODE){throw 'APK chưa được xác minh'}
$pem=($cert -join "`n") -replace '(?s).*-----BEGIN CERTIFICATE-----(.*?)-----END CERTIFICATE-----.*','$1' -replace '\s',''
$badging=& "$tools\aapt2.exe" dump badging $apk | Select-Object -First 1
if($badging -notmatch "name='com\.storevani\.smartrouter\.scr01' versionCode='(\d+)' versionName='([\d.]+)'"){throw 'Không đọc được phiên bản APK.'}
$Code,$Name=$Matches[1],$Matches[2]
$out=Join-Path $Root 'build\toolbox'
New-Item -ItemType Directory -Path $out -Force | Out-Null
$exe=Join-Path $out "SCR01-Toolbox-$Tool-x64.exe"
# Khóa công khai của bản Community. Toolbox chỉ nhận thông tin cập nhật do khóa này ký.
[IO.File]::WriteAllBytes("$out\Community.cer",[Convert]::FromBase64String($pem))
if((Get-FileHash "$out\Community.cer").Hash -ne '9B539FB579E559BA65FA7074C5337FB0F56A4987340911FEA60010B23C9A07D1'){throw 'Cần APK ký bằng khóa Community.'}
$account='999939666'
$jar=Get-ChildItem "$env:GRADLE_USER_HOME\caches\modules-2\files-2.1\com.google.zxing\core\3.5.3" -Recurse -Filter core-3.5.3.jar | Select-Object -First 1
if(!$jar -or (Get-FileHash $jar.FullName -Algorithm SHA1).Hash -ne 'CA1349214A356CD7958651B2D5A0E1F3811A9C4B'){throw 'Cần ZXing Core 3.5.3 trong cache Gradle.'}
function Invoke-CoffeeQr($mode,$image) {
    & "$env:JAVA_HOME\bin\java" -cp $jar.FullName "$PSScriptRoot\CoffeeQr.java" $account $mode $image
    if($LASTEXITCODE){throw 'Không xác minh được mã VietQR.'}
}
Invoke-CoffeeQr render "$out\Coffee.png"
$info='internal const string Hash="'+$hash+'"; internal const string Account="'+$account+'"; internal const string Tool="'+$Tool+'"; internal const string Name="'+$Name+'"; internal const long Code='+$Code+';'
$zips=@()
foreach($m in @(,@('scr01_sms','Sms'))){
    $zip="$out\$($m[0]).zip"
    python "$Root\scripts\pack-module.py" $m[0] $zip
    if($LASTEXITCODE){throw 'Cần Python 3 để đóng gói module.'}
    $version=((Get-Content "$Root\modules\$($m[0])\module.prop") -match '^version=') -replace '^version=',''
    $info+=' internal const string '+$m[1]+'Hash="'+(Get-FileHash $zip).Hash+'"; internal const string '+$m[1]+'Version="'+$version+'";'
    $zips+="/resource:$zip,$($m[0]).zip"
}
Set-Content "$out\BuildInfo.cs" ('static class BuildInfo {'+$info+'}')
$refs='PresentationFramework','PresentationCore','WindowsBase' | ForEach-Object {"/r:$fw\WPF\$_.dll"}
$sources=Get-ChildItem "$PSScriptRoot\*.cs" | ForEach-Object FullName
& "$fw\csc.exe" /nologo /codepage:65001 /target:winexe /platform:x64 /optimize+ /r:System.Xaml.dll /r:System.IO.Compression.dll /r:System.IO.Compression.FileSystem.dll /r:System.Web.Extensions.dll @refs "/resource:$apk,Router.apk" "/resource:$out\Coffee.png,Coffee.png" "/resource:$out\Community.cer,Community.cer" @zips "/out:$exe" "$out\BuildInfo.cs" @sources
if($LASTEXITCODE){throw 'Build lỗi'}
foreach($arg in '--test','--preview'){
    $p=Start-Process -FilePath $exe -ArgumentList $arg -WorkingDirectory $out -WindowStyle Hidden -PassThru
    if(!$p.WaitForExit(25000) -or $p.ExitCode -ne 0){throw "Lỗi $arg $($p.ExitCode)"}
}
Invoke-CoffeeQr verify "$out\page-10.png"
Get-FileHash $exe,"$out\scr01_sms.zip" | Format-List Hash,Path
