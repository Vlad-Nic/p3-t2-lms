import { useId, useState } from "react";

import Button from "../../../../components/atoms/Button.jsx";
import Card from "../atoms/Card.jsx";

const MAX_TITLE_LENGTH = 255;
const DEFAULT_PASSING_PERCENTAGE = 70;

function validateTitle(title) {
    const trimmedTitle = title.trim();

    if (trimmedTitle === "") {
        return "Assessment title is required.";
    }

    if (trimmedTitle.length > MAX_TITLE_LENGTH) {
        return "Assessment title must not exceed 255 characters.";
    }

    return "";
}

function validatePercentage(value) {
    if (value.trim() === "") {
        return "Passing percentage is required.";
    }

    const percentage = Number(value);

    if (
        !Number.isFinite(percentage)
        || percentage < 0
        || percentage > 100
    ) {
        return "Passing percentage must be between 0 and 100.";
    }

    if (!Number.isInteger(percentage)) {
        return "Passing percentage must be a whole number.";
    }

    return "";
}

export default function AssessmentForm({
    initialValues,
    onSubmit,
    onCancel,
    busy = false,
    disabled = false,
    heading = "Create assessment",
    submitLabel = "Create draft",
    className = "",
}) {
    const formId = useId();

    const titleId = `${formId}-title`;
    const descriptionId = `${formId}-description`;
    const percentageId = `${formId}-percentage`;

    const titleErrorId = `${titleId}-error`;
    const percentageErrorId = `${percentageId}-error`;
    const percentageHelpId = `${percentageId}-help`;

    const [title, setTitle] = useState(
        initialValues?.title ?? ""
    );

    const [description, setDescription] = useState(
        initialValues?.description ?? ""
    );

    const [passingPercentage, setPassingPercentage] =
        useState(
            String(
                initialValues?.passingPercentage
                ?? DEFAULT_PASSING_PERCENTAGE
            )
        );

    const [titleError, setTitleError] = useState("");
    const [percentageError, setPercentageError] =
        useState("");

    const isDisabled = busy || disabled;

    function handleTitleChange(event) {
        setTitle(event.target.value);
        setTitleError("");
    }

    function handlePercentageChange(event) {
        setPassingPercentage(event.target.value);
        setPercentageError("");
    }

    function handleSubmit(event) {
        event.preventDefault();

        if (isDisabled) {
            return;
        }

        const nextTitleError = validateTitle(title);

        const nextPercentageError =
            validatePercentage(passingPercentage);

        setTitleError(nextTitleError);
        setPercentageError(nextPercentageError);

        if (nextTitleError || nextPercentageError) {
            return;
        }

        onSubmit({
            title: title.trim(),
            description: description.trim(),
            passingPercentage: Number(passingPercentage),
        });
    }

    const formClassName = [
        "m4-assessment-form",
        className,
    ].filter(Boolean).join(" ");

    return (
        <Card
            as="form"
            className={formClassName}
            onSubmit={handleSubmit}
            noValidate
            aria-busy={busy}
        >
            <h2>{heading}</h2>

            <div className="m4-assessment-form-field">
                <label htmlFor={titleId}>
                    Assessment title
                </label>

                <input
                    id={titleId}
                    type="text"
                    value={title}
                    onChange={handleTitleChange}
                    maxLength={MAX_TITLE_LENGTH}
                    required
                    disabled={isDisabled}
                    aria-invalid={Boolean(titleError)}
                    aria-describedby={
                        titleError
                            ? titleErrorId
                            : undefined
                    }
                />

                {titleError && (
                    <p
                        id={titleErrorId}
                        className="m4-assessment-form-error"
                        role="alert"
                    >
                        {titleError}
                    </p>
                )}
            </div>

            <div className="m4-assessment-form-field">
                <label htmlFor={descriptionId}>
                    Description
                </label>

                <textarea
                    id={descriptionId}
                    value={description}
                    onChange={event =>
                        setDescription(event.target.value)
                    }
                    rows={4}
                    disabled={isDisabled}
                />
            </div>

            <div className="m4-assessment-form-field">
                <label htmlFor={percentageId}>
                    Passing percentage
                </label>

                <input
                    id={percentageId}
                    type="number"
                    value={passingPercentage}
                    onChange={handlePercentageChange}
                    min={0}
                    max={100}
                    step="1"
                    required
                    disabled={isDisabled}
                    aria-invalid={Boolean(percentageError)}
                    aria-describedby={
                        percentageError
                            ? `${percentageHelpId} ${percentageErrorId}`
                            : percentageHelpId
                    }
                />

                <p
                    id={percentageHelpId}
                    className="m4-assessment-form-help"
                >
                    Enter a whole-number percentage between 0 and 100.
                </p>

                {percentageError && (
                    <p
                        id={percentageErrorId}
                        className="m4-assessment-form-error"
                        role="alert"
                    >
                        {percentageError}
                    </p>
                )}
            </div>

            <div className="m4-assessment-form-actions">
                <Button
                    type="submit"
                    className="m4-button-primary"
                    disabled={isDisabled}
                >
                    {busy ? "Saving..." : submitLabel}
                </Button>

                {onCancel && (
                    <Button
                        type="button"
                        className="m4-button-secondary"
                        onClick={onCancel}
                        disabled={isDisabled}
                    >
                        Cancel
                    </Button>
                )}
            </div>
        </Card>
    );
}