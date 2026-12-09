
import Button from "../../../../components/atoms/Button.jsx";

export default function AssessmentResult({
    result,
    detail,
    onRetake,
    onBack,
    busy = false,
    historical = false,
    trainer = false
}) {
    const { attempt, answers } = result;
    const passMark = attempt.passingPercentage ?? detail?.assessment?.passingPercentage;

    return (
        <section className="m4-assessment-workspace">

            <div className="m4-card m4-result-card">

                <div
                    className={
                        "m4-score-circle " +
                        (attempt.passed
                            ? "m4-score-passed"
                            : "m4-score-failed")
                    }
                >
                    <strong>
                        {Number(attempt.percentage).toFixed(0)}%
                    </strong>
                    <span>{trainer ? "LEARNER SCORE" : "YOUR SCORE"}</span>
                </div>

                <span className={
                    attempt.passed
                        ? "m4-status"
                        : "m4-failed-status"
                }>
                    {attempt.passed
                        ? "Assessment passed"
                        : "Assessment not passed"}
                </span>

                {!trainer && <><h2>
                    {attempt.passed
                        ? "Well done."
                        : "Keep practicing."}
                </h2>

                <p>
                    {attempt.passed
                        ? "You've demonstrated your understanding."
                        : "Review the material and try again."}
                </p></>}

                <div className="m4-summary-grid">
                    <div>
                        <strong>
                            {attempt.score}/{attempt.maxScore}
                        </strong>
                        <p>Points earned</p>
                    </div>

                    <div>
                        <strong>
                            {passMark != null ? `${passMark}%` : "Unavailable"}
                        </strong>
                        <p>Pass mark</p>
                    </div>

                </div>
            </div>

            <div className="m4-card">
                <h2>Answer breakdown</h2>
                {!detail?.questions && (passMark == null || answers.some(a => a.questionText == null)) && <p>{passMark == null && answers.every(a => a.questionText == null) ? "Question text and pass mark are unavailable for this historical attempt. Recorded scores are shown below." : "Some historical metadata is unavailable. Recorded scores are shown below."}</p>}

                {answers.map(answer => {
                    const question = detail?.questions?.find(
                        q => q.id === answer.questionId
                    );

                    const option = question?.options?.find(
                        o => o.id === answer.selectedOptionId
                    );

                    return (
                        <div
                            className="m4-answer-review"
                            key={answer.id}
                        >
                            <strong>{answer.questionText ?? question?.questionText ?? `Question #${answer.questionId}`}</strong>

                            <p>
                                {trainer ? "Selected answer" : "Your answer"}: {answer.selectedOptionText ?? option?.optionText ?? `Option #${answer.selectedOptionId}`}
                            </p>

                            <span className={
                                answer.awardedPoints > 0
                                    ? "m4-status"
                                    : "m4-failed-status"
                            }>
                                {answer.awardedPoints}{(answer.maxPoints ?? question?.points) != null ? `/${answer.maxPoints ?? question.points}` : ""} points
                            </span>
                        </div>
                    );
                })}
            </div>

            {!trainer && <div className="m4-attempt-actions">
                <Button
                    className="m4-button-secondary"
                    disabled={busy}
                    onClick={onBack}
                >
                    Back to assessments
                </Button>

                {!historical && onRetake && <Button
                    className="m4-button-primary"
                    disabled={busy}
                    onClick={onRetake}
                >
                    Retake assessment
                </Button>}
            </div>}
        </section>
    );
}
