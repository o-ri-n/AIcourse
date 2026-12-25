# 品質チェックの一括実行(Issue #21)
# 使い方(リポジトリのルートで):
#   powershell -NoProfile -ExecutionPolicy RemoteSigned -File scripts\quality-check.ps1 [-Target all|frontend|backend]
# 終了コード: 対象の項目がすべて成功なら 0。失敗または未実行が 1 つでもあれば 1
# このスクリプトは、DB やサーバーの起動・停止、npm install、コードの修正を行わない
# このファイルは UTF-8(BOM あり)で保存する。BOM がないと、Windows PowerShell 5.1 で日本語が文字化けする
param(
  [ValidateSet('all', 'frontend', 'backend')]
  [string]$Target = 'all'
)

$ErrorActionPreference = 'Continue'
$repoRoot = Split-Path -Parent $PSScriptRoot
$reportDir = Join-Path $repoRoot ('quality-reports\' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
$results = New-Object System.Collections.Generic.List[object]

function Add-Result([string]$name, [string]$status, [string]$detail, [string[]]$locations = @()) {
  # status は「成功」「失敗」「未実行」のいずれか
  $results.Add([pscustomobject]@{ Name = $name; Status = $status; Detail = $detail; Locations = @($locations) })
}

function Invoke-Logged([string]$logName, [scriptblock]$command) {
  # 出力(標準エラーを含む)をログに保存し、行の配列と終了コードを返す
  $global:LASTEXITCODE = $null
  $lines = @(& $command 2>&1 | ForEach-Object { "$_" -replace '\x1b\[[0-9;]*m', '' })
  $exitCode = $global:LASTEXITCODE
  $lines | Out-File -FilePath (Join-Path $reportDir $logName) -Encoding utf8
  return [pscustomobject]@{ Lines = $lines; ExitCode = $exitCode }
}

# ---------------- frontend(lint、build) ----------------

function Invoke-FrontendCheck {
  if (-not (Test-Path frontend\node_modules)) {
    Add-Result 'frontend lint' '未実行' 'frontend\node_modules がありません。frontend で npm install を実行してください'
    Add-Result 'frontend build' '未実行' 'frontend\node_modules がありません。frontend で npm install を実行してください'
    return
  }
  Push-Location frontend
  try {
    Write-Host 'frontend lint を実行しています...'
    $lint = Invoke-Logged 'lint.log' { npm.cmd run lint -- --format=unix }
    # unix 形式: ファイル:行:列: メッセージ [Warning または Error/ルール名]
    $findings = @($lint.Lines | Where-Object { $_ -match '^.+:\d+:\d+: ' })
    $warnings = @($findings | Where-Object { $_ -match '\[Warning' }).Count
    if ($lint.ExitCode -eq 0) { Add-Result 'frontend lint' '成功' "警告 $warnings 件" $findings }
    else {
      if ($findings.Count -eq 0) { $findings = @($lint.Lines | Select-Object -Last 20) }
      Add-Result 'frontend lint' '失敗' "終了コード $($lint.ExitCode)" $findings
    }

    Write-Host 'frontend build(型チェックを含む)を実行しています...'
    $build = Invoke-Logged 'build.log' { npm.cmd run build }
    if ($build.ExitCode -eq 0) { Add-Result 'frontend build' '成功' '' }
    else {
      $errorLines = @($build.Lines | Where-Object { $_ -match '\(\d+,\d+\): error|:\d+:\d+|error TS\d+' })
      if ($errorLines.Count -eq 0) { $errorLines = @($build.Lines | Select-Object -Last 20) }
      Add-Result 'frontend build' '失敗' "終了コード $($build.ExitCode)" $errorLines
    }
  }
  finally { Pop-Location }
}

# ---------------- backend の安全確認 ----------------
# Test-TestConnectionTarget と Get-DbSnapshot は、README.md の「テストの実行」の節と同じもの。
# 片方を変えるときは、もう片方も変える

function Test-TestConnectionTarget {
  # 戻り値: 問題点の文字列の配列。空なら、意図した接続先であることを確認できた。確認できないことも、問題として返す
  $problems = New-Object System.Collections.Generic.List[string]
  try {
    # 1. 接続先に影響する環境変数(値は表示しない)
    $names = 'DB_HOST','DB_PORT','DB_NAME','DB_USER','DB_PASSWORD','RUN_EMPTY_DB_TEST','SPRING_DATASOURCE_URL','SPRING_DATASOURCE_USERNAME','SPRING_DATASOURCE_PASSWORD','SPRING_PROFILES_ACTIVE','SPRING_CONFIG_LOCATION','SPRING_CONFIG_ADDITIONAL_LOCATION','SPRING_APPLICATION_JSON','JAVA_TOOL_OPTIONS','_JAVA_OPTIONS','JDK_JAVA_OPTIONS','GRADLE_OPTS'
    $inUse = @($names | Where-Object { [Environment]::GetEnvironmentVariable($_) })
    if ($inUse.Count -gt 0) { $problems.Add("接続先に影響する環境変数が設定されています: $($inUse -join ', ')") }

    # 2. 設定ファイルなどによる、接続先の上書きがないこと
    $datasourceLines = @(Get-Content backend\src\main\resources\application.properties -Encoding UTF8 -ErrorAction Stop | Where-Object { $_ -match '^\s*spring\.datasource\.' })
    if ($datasourceLines -notcontains 'spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:kanban}') { $problems.Add("application.properties の接続 URL が既定と異なります") }
    if ($datasourceLines -notcontains 'spring.datasource.username=${DB_USER:kanban}') { $problems.Add("application.properties のユーザー名が既定と異なります") }
    $configFiles = @(Get-ChildItem backend\src -Recurse -File -Include application*,bootstrap*,*.yml,*.yaml,*.properties -ErrorAction Stop)
    if ($configFiles.Count -ne 1) { $problems.Add("application.properties 以外の設定ファイルがあります") }
    if (Test-Path backend\src\test\resources) { $problems.Add("backend\src\test\resources があります(テスト用の設定の可能性)") }
    $overridePattern = 'TestPropertySource|DynamicPropertySource|ActiveProfiles|System\.setProperty|spring\.datasource'
    if (@(Get-ChildItem backend\src\test -Recurse -Filter *.java -ErrorAction Stop | Select-String -Pattern $overridePattern -ErrorAction Stop).Count -gt 0) { $problems.Add("テストコードに、接続先を上書きする記述があります") }
    foreach ($buildFile in 'backend\build.gradle.kts','backend\settings.gradle.kts') {
      if (@(Select-String -Path $buildFile -Pattern 'systemProp|environment\(|jvmArgs|spring\.datasource|System\.getenv|jdbc:' -ErrorAction Stop).Count -gt 0) { $problems.Add("$buildFile に、接続先を上書きし得る記述があります") }
    }
    foreach ($gradleFile in 'backend\gradle.properties', (Join-Path $env:USERPROFILE '.gradle\gradle.properties'), (Join-Path $env:USERPROFILE '.gradle\init.gradle')) {
      if (Test-Path $gradleFile) { $problems.Add("$gradleFile があります(内容を確認してください)") }
    }

    # 3. Docker の kanban-db が running/healthy で、公開ポートが 5432 番であること
    $dbState = docker inspect kanban-db --format '{{.State.Status}}/{{.State.Health.Status}}'
    if ($LASTEXITCODE -ne 0) { $problems.Add("kanban-db の状態を取得できません(終了コード $LASTEXITCODE)") }
    elseif ($dbState -ne 'running/healthy') { $problems.Add("kanban-db が running/healthy ではありません: $dbState") }
    $portsJson = docker inspect kanban-db --format '{{json .NetworkSettings.Ports}}'
    if ($LASTEXITCODE -ne 0) { $problems.Add("kanban-db の公開ポートを取得できません(終了コード $LASTEXITCODE)") }
    else {
      $hostPorts = @((($portsJson | ConvertFrom-Json).'5432/tcp') | ForEach-Object { $_.HostPort } | Select-Object -Unique)
      if ($hostPorts.Count -ne 1 -or $hostPorts[0] -ne '5432') { $problems.Add("公開ポートが 5432 番ではありません: $($hostPorts -join ', ')") }
    }
  }
  catch { $problems.Add("確認できない項目があります(" + $_.Exception.GetType().Name + ")。意図した接続先であることを確認できないため、テストを実行しません") }
  return $problems.ToArray()
}

function Get-DbSnapshot([string]$dbName) {
  # 読み取り専用トランザクションの中の SELECT だけを実行する。
  # 戻り値: 「件数|内容の MD5|IDENTITY の状態(last_value/is_called)」。取得できない場合は $null
  $sql = "BEGIN TRANSACTION READ ONLY; select (select count(*) from cards) || '|' || coalesce((select md5(string_agg(c::text, '|' order by c.id)) from cards c), '-') || '|' || (select format('%s/%s', last_value, is_called) from cards_id_seq) || '|' || current_setting('transaction_read_only'); COMMIT;"
  $out = docker compose exec -T db psql -U kanban -d $dbName -q -v ON_ERROR_STOP=1 -At -c $sql
  if ($LASTEXITCODE -ne 0) { return $null }
  $dataLines = @(@($out) | ForEach-Object { "$_" } | Where-Object { $_ -match '^\d+\|([0-9a-f]{32}|-)\|\d+/(t|f|true|false)\|on$' })
  if ($dataLines.Count -ne 1) { return $null }
  return ($dataLines[0] -replace '\|on$', '')
}

# ---------------- backend のテスト ----------------

function Invoke-BackendRun([string]$label, [string[]]$testFilters, [hashtable]$testEnv) {
  # 1 回分のテスト(A または B)を実行し、結果を記録する。成功なら $true
  $name = "backend test $label"

  $connectionProblems = @(Test-TestConnectionTarget)
  if ($connectionProblems.Count -gt 0) {
    Add-Result $name '未実行' '接続先の安全性を確認できないため、テストを実行しません' $connectionProblems
    return $false
  }
  $kanbanBefore = Get-DbSnapshot 'kanban'
  $testDbBefore = Get-DbSnapshot 'kanban_test'
  if ($null -eq $kanbanBefore -or $null -eq $testDbBefore) {
    Add-Result $name '未実行' '実行前の DB の状態を取得できません(kanban_test がない場合を含む)'
    return $false
  }
  if (($testDbBefore -split '\|')[0] -ne '0') {
    Add-Result $name '未実行' "kanban_test の cards が 0 件ではありません($testDbBefore)"
    return $false
  }

  Write-Host "$name を実行しています..."
  $saved = @{}
  foreach ($k in @($testEnv.Keys)) { $saved[$k] = [Environment]::GetEnvironmentVariable($k, 'Process') }
  $gradleArgs = @('cleanTest', 'test') + @($testFilters | ForEach-Object { '--tests'; $_ }) + @('--no-build-cache', '--console=plain')
  $startedAt = Get-Date
  $run = $null
  Push-Location backend
  try {
    foreach ($k in @($testEnv.Keys)) { [Environment]::SetEnvironmentVariable($k, $testEnv[$k], 'Process') }
    $run = Invoke-Logged "backend-$label.log" { .\gradlew.bat @gradleArgs }
  }
  finally {
    Pop-Location
    foreach ($k in @($testEnv.Keys)) { [Environment]::SetEnvironmentVariable($k, $saved[$k], 'Process') }
  }

  $problems = New-Object System.Collections.Generic.List[string]
  if ($null -eq $run.ExitCode -or $run.ExitCode -ne 0) { $problems.Add("Gradle の終了コードが 0 ではありません($($run.ExitCode))") }
  $taskLines = @($run.Lines | Where-Object { $_ -match '^> Task :test(\s|$)' })
  if ($taskLines.Count -lt 1) { $problems.Add('test タスクの実行を、Gradle の出力から確認できません') }
  elseif (@($taskLines | Where-Object { $_ -match 'UP-TO-DATE|FROM-CACHE|NO-SOURCE|SKIPPED' }).Count -gt 0) { $problems.Add('test タスクが実行されていません') }

  # コンパイルエラーの行(ファイル:行)
  foreach ($line in @($run.Lines | Where-Object { $_ -match '\.java:\d+: ' })) { $problems.Add($line.Trim()) }

  # 結果の XML を集計する。次の cleanTest で消えるため、ここで読み取り、控えもコピーする
  $total = 0; $skipped = 0; $failed = 0; $errors = 0
  $xmlDir = Join-Path $reportDir "backend-$label-xml"
  $files = @(Get-ChildItem backend\build\test-results\test\TEST-*.xml -ErrorAction SilentlyContinue)
  if ($files.Count -eq 0) { $problems.Add('結果の XML がありません') }
  else { New-Item -ItemType Directory -Force $xmlDir | Out-Null }
  foreach ($file in $files) {
    Copy-Item $file.FullName $xmlDir
    $suite = ([xml](Get-Content $file.FullName -Raw -Encoding UTF8)).testsuite
    $total += [int]$suite.tests; $skipped += [int]$suite.skipped; $failed += [int]$suite.failures; $errors += [int]$suite.errors
    if ($file.LastWriteTime -lt $startedAt.AddSeconds(-2)) { $problems.Add("今回の実行結果であることを確認できない XML があります: $($file.Name)") }
    foreach ($case in @($suite.SelectNodes('testcase[failure or error]'))) {
      $node = $case.SelectSingleNode('failure|error')
      $message = ("$($node.message)" -split "`r?`n")[0]
      $at = @("$($node.InnerText)" -split "`r?`n" | Where-Object { $_ -match 'at .*com\.example\.kanban.*\.java:\d+' } | Select-Object -First 1)
      $problems.Add("$($case.classname).$($case.name): $message $(if ($at.Count) { $at[0].Trim() })")
    }
  }
  # クラスごとの期待件数は照合しない(Issue #21)。失敗・エラー・スキップが 0 で、1 件以上であることを確認する
  if ($failed -gt 0 -or $errors -gt 0) { $problems.Add("失敗 $failed 件、エラー $errors 件があります") }
  if ($skipped -gt 0) { $problems.Add("スキップが $skipped 件あります。スキップは成功ではありません") }
  if ($total -lt 1) { $problems.Add('実行されたテストがありません') }

  # DB が守られたことの確認: kanban は変化なし。kanban_test は 0 件(IDENTITY の進行は許容)
  $kanbanAfter = Get-DbSnapshot 'kanban'
  $testDbAfter = Get-DbSnapshot 'kanban_test'
  if ($null -eq $kanbanAfter -or $kanbanAfter -ne $kanbanBefore) { $problems.Add("kanban が実行前と同じであることを確認できません(前: $kanbanBefore / 後: $kanbanAfter)") }
  if ($null -eq $testDbAfter -or ($testDbAfter -split '\|')[0] -ne '0') { $problems.Add("kanban_test の cards が 0 件のままであることを確認できません($testDbAfter)") }

  $detail = "実行 $total 件 / 失敗 $failed / エラー $errors / スキップ $skipped。kanban: $kanbanAfter / kanban_test: $testDbAfter"
  if ($problems.Count -eq 0) { Add-Result $name '成功' $detail; return $true }
  Add-Result $name '失敗' $detail $problems.ToArray()
  return $false
}

function Invoke-BackendCheck {
  # A: card パッケージ(kanban_test)。A が成功した場合だけ、B(環境変数なし。kanban)に進む
  $okA = $false
  try {
    $okA = Invoke-BackendRun 'A' @('com.example.kanban.card.*') @{ DB_NAME = 'kanban_test'; RUN_EMPTY_DB_TEST = 'true' }
  }
  catch { Add-Result 'backend test A' '失敗' "処理中にエラーが発生しました: $($_.Exception.Message)" }
  if (-not $okA) {
    Add-Result 'backend test B' '未実行' 'A が成功していないため、実行しません'
    return
  }
  try {
    $null = Invoke-BackendRun 'B' @('com.example.kanban.DatabaseConnectionTest', 'com.example.kanban.KanbanBackendApplicationTests') @{}
  }
  catch { Add-Result 'backend test B' '失敗' "処理中にエラーが発生しました: $($_.Exception.Message)" }
}

# ---------------- 実行と結果の表示 ----------------

New-Item -ItemType Directory -Force $reportDir | Out-Null
$savedEncoding = [Console]::OutputEncoding
Push-Location $repoRoot
try {
  [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
  if ($Target -ne 'backend') { Invoke-FrontendCheck }
  if ($Target -ne 'frontend') { Invoke-BackendCheck }

  $summary = New-Object System.Collections.Generic.List[string]
  $summary.Add("品質チェックの結果(対象: $Target)")
  foreach ($r in $results) {
    $summary.Add("[$($r.Status)] $($r.Name) $($r.Detail)")
    foreach ($location in $r.Locations) { $summary.Add("    $location") }
  }
  $notOk = @($results | Where-Object { $_.Status -ne '成功' }).Count
  $overall = if ($results.Count -gt 0 -and $notOk -eq 0) { '成功' } else { '失敗(失敗または未実行の項目があります)' }
  $summary.Add("総合判定: $overall")
  $summary.Add("ログ: $reportDir")
  $summary | Out-File -FilePath (Join-Path $reportDir 'summary.txt') -Encoding utf8
  $summary | ForEach-Object { Write-Host $_ }
}
finally {
  Pop-Location
  [Console]::OutputEncoding = $savedEncoding
}
if ($overall -eq '成功') { exit 0 } else { exit 1 }
