import { useId } from "react";

export default function CourseSelector({
    courses,
    value,
    onChange,
    label = "Course",
    disabled = false,
    className = "",
}) {
    const selectId = useId();

    const availableCourses = Array.isArray(courses)
        ? courses
        : [];

    const hasCourses = availableCourses.length > 0;
    const isDisabled = disabled || !hasCourses;

    const selectedCourse = availableCourses.find(
        course => String(course.id) === String(value)
    );

    const selectedValue = selectedCourse
        ? String(selectedCourse.id)
        : "";

    function handleChange(event) {
        if (isDisabled) {
            return;
        }

        const nextValue = event.target.value;

        const nextCourse = availableCourses.find(
            course => String(course.id) === nextValue
        );

        onChange(nextCourse ? nextCourse.id : null);
    }

    const selectorClassName = [
        "m4-course-selector",
        className,
    ].filter(Boolean).join(" ");

    return (
        <div className={selectorClassName}>
            <label htmlFor={selectId}>
                {label}
            </label>

            <select
                id={selectId}
                value={selectedValue}
                onChange={handleChange}
                disabled={isDisabled}
            >
                <option value="">
                    {hasCourses
                        ? "Select a course"
                        : "No courses available"}
                </option>

                {availableCourses.map(course => (
                    <option
                        key={course.id}
                        value={String(course.id)}
                    >
                        {course.title}
                    </option>
                ))}
            </select>
        </div>
    );
}