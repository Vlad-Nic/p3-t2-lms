# Windows PowerShell 5.1 / PowerShell 7. Run against disposable local Compose data.
[CmdletBinding()]
param(
    [switch]$FullFlow,
    [ValidateRange(35,180)][int]$WaitSeconds = 45
)
$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080/api/v1'
$learnerId = '30000000-0000-4000-8000-000000000001'
$trainerId = '20000000-0000-4000-8000-000000000001'
$published = '21000000-0000-4000-8000-000000000001'
$draft = '21000000-0000-4000-8000-000000000004'
$seedPassword = Read-Host 'Enter DEV_SEED_PASSWORD (local Compose only)' -AsSecureString

function Request {
    param([string]$Method, [string]$Path, [hashtable]$Headers = @{},
          $Body = $null, [int]$Expected = 200, [switch]$ReturnError)
    $argsMap = @{ Method=$Method; Uri="$base$Path"; Headers=$Headers;
                  UseBasicParsing=$true; TimeoutSec=15; ErrorAction='Stop' }
    if ($null -ne $Body) {
        $argsMap.Body = ConvertTo-Json -InputObject $Body -Depth 10 -Compress
        $argsMap.ContentType = 'application/json'
    }
    try {
        $r = Invoke-WebRequest @argsMap
    } catch {
        $resp = $_.Exception.Response
        if ($null -eq $resp) { throw "$Method $Path failed: $($_.Exception.Message)" }
        $code = [int]$resp.StatusCode
        $errorBody = $_.ErrorDetails.Message
        if (-not $errorBody -and $resp -is [System.Net.HttpWebResponse]) {
            $reader = New-Object System.IO.StreamReader($resp.GetResponseStream())
            try { $errorBody = $reader.ReadToEnd() } finally { $reader.Dispose() }
        }
        if ($code -ne $Expected) { throw "$Method $Path expected HTTP $Expected, got $code. $errorBody" }
        if ($ReturnError) {
            if (-not $errorBody) { throw "$Method $Path returned HTTP $code without a readable error body." }
            return (ConvertFrom-Json -InputObject $errorBody)
        }
        return
    }
    if ([int]$r.StatusCode -ne $Expected) { throw "$Method $Path expected HTTP $Expected, got $($r.StatusCode)" }
    if ($r.Content) { return (ConvertFrom-Json -InputObject $r.Content) }
}

function Require($condition, [string]$message) {
    if (-not $condition) { throw $message }
}
function SignIn([string]$email, [string]$id) {
    $credential = New-Object System.Management.Automation.PSCredential($email, $seedPassword)
    $login = Request POST '/auth/login' -Body @{email=$email; password=$credential.GetNetworkCredential().Password}
    Require ($login.accessToken) "No access token returned for $email"
    $headers = @{Authorization="Bearer $($login.accessToken)"}
    $me = Request GET '/users/me' $headers
    Require ($me.id -eq $id -and $me.status -eq 'ACTIVE') "Unexpected identity for $email"
    return $headers
}
function CheckEligibility([string]$courseId, [bool]$enrolled) {
    $actual = Request GET "/courses/$courseId/enrollments/me" $learner
    Require ($actual.enrolled -is [bool] -and $actual.enrolled -eq $enrolled) "Eligibility mismatch for $courseId"
}
function Wait-Enrollment([string]$id, [string]$expected, [string]$reason = '') {
    $deadline = [DateTime]::UtcNow.AddSeconds($WaitSeconds)
    $last = ''
    do {
        $row = Request GET "/enrollments/$id" $learner
        if ($row.status -ne $last) { Write-Host "  $id : $($row.status)"; $last = $row.status }
        if ($row.status -eq $expected) {
            if ($reason) { Require ($row.rejectionReason -eq $reason) "Expected $reason; got $($row.rejectionReason)" }
            return $row
        }
        if ($row.status -in @('REJECTED','CANCELLED','COMPLETED') -or
            ($row.status -eq 'CONFIRMED' -and $expected -eq 'REJECTED')) {
            throw "Unexpected terminal status $($row.status), reason $($row.rejectionReason)"
        }
        Start-Sleep -Milliseconds 750
    } while ([DateTime]::UtcNow -lt $deadline)
    throw "Enrollment $id did not reach $expected in $WaitSeconds seconds (last: $last)."
}
function Start-Enrollment([string]$courseId, [string]$expected, [string]$reason = '') {
    $created = Request POST "/courses/$courseId/enrollments" $learner -Expected 202
    Require ($created.enrollmentId -and $created.status -eq 'PENDING' -and
        $created.courseId -eq $courseId -and $created.learnerId -eq $learnerId) 'Unexpected enrollment response.'
    Write-Host "  $($created.enrollmentId) : PENDING (HTTP 202)"
    return (Wait-Enrollment $created.enrollmentId $expected $reason)
}

$learner = SignIn 'learner1@lms.local' $learnerId
$trainer = SignIn 'trainer1@lms.local' $trainerId
$other = SignIn 'trainer2@lms.local' '20000000-0000-4000-8000-000000000002'
$seedPassword.Dispose()
Request GET '/enrollments' -Expected 401
$seedCourse = Request GET "/courses/$published" $learner
Require ($seedCourse.status -eq 'PUBLISHED') 'Published seed course is missing or changed.'
$draftCourse = Request GET "/courses/$draft" $other
Require ($draftCourse.status -eq 'DRAFT') 'Draft seed course is missing or changed.'
CheckEligibility $draft $false

if (-not $FullFlow) {
    $history = @(Request GET '/enrollments' $learner)
    $live = @($history | Where-Object { $_.courseId -eq $published -and $_.status -in @('PENDING','CONFIRMED','COMPLETED') })
    Require ($live.Count -eq 0) 'Learner already has a live enrollment for the published seed. Use a fresh disposable demo environment or run -FullFlow (creates a separate course).'
    CheckEligibility $published $false
    Write-Host 'Published seed: expect CONFIRMED'
    $confirmed = Start-Enrollment $published 'CONFIRMED'
    CheckEligibility $published $true
    $null = Request GET "/courses/$published/content" $learner
    Request POST "/courses/$published/enrollments" $learner -Expected 409
    Write-Host 'Draft seed: expect REJECTED / COURSE_NOT_PUBLISHED'
    $rejected = Start-Enrollment $draft 'REJECTED' 'COURSE_NOT_PUBLISHED'
    CheckEligibility $draft $false
    Request GET "/courses/$draft/content" $learner -Expected 403
    Write-Host 'PASS: published and draft saga, duplicate prevention, M3 access, JWT.'
    return
}

# Full-flow uses a new dedicated course each run rather than mutate published seed courses.
$tag = [Guid]::NewGuid().ToString('N').Substring(0,8)
$course = Request POST '/courses' $trainer -Expected 201 -Body @{
    title="M4 integration $tag"; description='Local cross-service smoke test'
    categoryId='11000000-0000-4000-8000-000000000001'; trainerId=$trainerId; level='BEGINNER'
}
$c = $course.id
$null = Request PATCH "/courses/$c/publish" $trainer
# TEMPORARY WORKAROUND: Populate Module 3's course_ref projection.
# Uncomment lines 128 to 140 for local testing
# Will be removed once content-service implements course synchronization.
<# Write-Host "Seeding course_ref for course $c"
$sql = "INSERT INTO course_ref (course_id, status, synced_at, created_by) VALUES ('$c', 'PUBLISHED', UTC_TIMESTAMP(6), '$trainerId');"
Push-Location infra
try {
    docker compose exec mysql mysql -u content_user -p content_db -e $sql
    if ($LASTEXITCODE -ne 0) {
        throw "Temporary course_ref seeding failed."
    }
}
finally {
    Pop-Location
}
Write-Host "Course reference created successfully." #>
CheckEligibility $c $false
Request GET "/courses/$c/content" $learner -Expected 403
Request GET "/courses/$c/assessments" $other -Expected 403
$module = Request POST "/courses/$c/modules" $trainer -Expected 201 -Body @{
    title='Demo module'; description='Integration only'; createdBy=$trainerId
}
$lesson = Request POST "/modules/$($module.id)/lessons" $trainer -Expected 201 -Body @{
    title='Required lesson'; description='Integration only'; required=$true; createdBy=$trainerId
}
$a = Request POST "/courses/$c/assessments" $trainer -Expected 201 -Body @{
    title='Demo quiz'; description='Integration only'; passingPercentage=70
}
$yes = [Guid]::NewGuid().ToString()
$no = [Guid]::NewGuid().ToString()
$q = Request POST "/assessments/$($a.id)/questions" $trainer -Expected 201 -Body @{
    position=1; prompt='Does the saga validate the course?'; type='SINGLE_CHOICE'; points=1
    options=@(@{id=$yes;text='Yes'},@{id=$no;text='No'}); correctAnswers=@($yes)
}
$null = Request POST "/assessments/$($a.id)/publish" $trainer
$e = Start-Enrollment $c 'CONFIRMED'
CheckEligibility $c $true
$null = Request GET "/courses/$c/content" $learner
$detail = Request GET "/learner-assessments/$($a.id)" $learner
Require (@($detail.questions).Count -eq 1 -and $null -eq $detail.questions[0].PSObject.Properties['correctAnswers']) 'Learner question response is incorrect or leaks answers.'
$submission = @{answers=@(@{questionId=$q.id;selectedOptionIds=@($yes)})}
$attempt = Request POST "/assessments/$($a.id)/attempts" $learner -Expected 201 -Body $submission
Require ($attempt.passed -eq $true -and $attempt.score -eq 1 -and $attempt.enrollmentId -eq $e.enrollmentId) 'Unexpected grading result.'
Request POST "/enrollments/$($e.enrollmentId)/reviews" $learner -Expected 403 -Body @{rating=5;comment='Not eligible yet'}
$null = Request POST "/learners/$learnerId/lessons/$($lesson.id)/complete" $learner
$null = Wait-Enrollment $e.enrollmentId 'COMPLETED'
CheckEligibility $c $true
Request POST "/assessments/$($a.id)/attempts" $learner -Expected 403 -Body $submission
$past = Request GET "/attempts/$($attempt.id)" $learner
Require ($past.id -eq $attempt.id) 'Attempt history disappeared.'
# M5 projection is asynchronous. Only retry the expected not-yet-eligible 403.
$review = $null
$deadline = [DateTime]::UtcNow.AddSeconds($WaitSeconds)
do {
    try {
        $review = Request POST "/enrollments/$($e.enrollmentId)/reviews" $learner -Expected 201 -Body @{rating=5;comment='Local integration smoke test'}
    } catch {
        if ($_.Exception.Message -notmatch '(?s)expected HTTP 201, got 403.*REVIEW_NOT_ALLOWED') { throw }
        Start-Sleep -Seconds 1
    }
} until ($review -or [DateTime]::UtcNow -ge $deadline)
Require ($review.id) 'Review eligibility did not propagate.'
$null = Request PATCH "/courses/$c/archive" $trainer
# Check completed history still exists; archive processing is asynchronous.
$deadline = [DateTime]::UtcNow.AddSeconds($WaitSeconds)
do {
    $archiveError = Request POST "/courses/$c/enrollments" $learner -Expected 409 -ReturnError
    if ($archiveError.code -eq 'COURSE_ARCHIVED') { break }
    Require ($archiveError.code -eq 'DUPLICATE_ENROLLMENT') "Unexpected archive response: $($archiveError.code)"
    Start-Sleep -Seconds 1
} while ([DateTime]::UtcNow -lt $deadline)
Require ($archiveError.code -eq 'COURSE_ARCHIVED') 'M4 did not receive CourseArchived.'
$null = Wait-Enrollment $e.enrollmentId 'COMPLETED'
Write-Host "PASS: M1/M2/M3/M4/M5 full flow. Course $c, enrollment $($e.enrollmentId), attempt $($attempt.id), review $($review.id)."
Write-Host 'M6 notification listener and live AI drafting are outside this verified flow.'
