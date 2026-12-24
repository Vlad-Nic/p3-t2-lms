import { useId } from 'react';

export default function MetricCard({ label, value }) {
  // Connect the card to its visible heading.
  const headingId = useId();

  return (
    <section
      className="m6-reporting__metric"
      aria-labelledby={headingId}
    >
      <h3 id={headingId}>{label}</h3>
      <p
        className={`m6-reporting__metric-value${
          typeof value === 'number' ? '' : ' m6-reporting__metric-value--text'
        }`}
      >
        {value}
      </p>
    </section>
  );
}
