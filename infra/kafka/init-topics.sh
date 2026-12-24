#!/usr/bin/env bash
set -euo pipefail
broker="${KAFKA_BOOTSTRAP_SERVERS:-kafka:9092}"
cli=/opt/kafka/bin/kafka-topics.sh
# HLD/LLD section 4.7 (American spelling) plus the implemented M3 split topics.
topics=(
  lms.saga.enrollment.commands
  lms.saga.enrollment.replies
  lms.enrollment.events
  lms.course.events
  lms.content.events
  lms.assessment.events
  lms.review.events
  lms.identity.events
  content.module.created
  content.lesson.added
  content.progress.updated
  content.lesson.completed
  content.course.completed
)
# Retrieve existing topics once to avoid unnecessary creation calls.
existing_topics=$("$cli" --bootstrap-server "$broker" --list)
ensure_topic() {
  local topic="$1" describe partitions replicas

  # Only create the topic if it does not already exist.
  if ! grep -Fxq -- "$topic" <<< "$existing_topics"; then
    "$cli" --bootstrap-server "$broker" --create --if-not-exists \
      --topic "$topic" --partitions 3 --replication-factor 1
  fi

  # Verify current topic configuration.
  describe=$("$cli" --bootstrap-server "$broker" --describe --topic "$topic")

  partitions=$(awk '/PartitionCount:/ {for(i=1;i<=NF;i++) if($i=="PartitionCount:"){print $(i+1);exit}}' <<< "$describe")

  replicas=$(awk '/ReplicationFactor:/ {for(i=1;i<=NF;i++) if($i=="ReplicationFactor:"){print $(i+1);exit}}' <<< "$describe")

  if [[ ! "$partitions" =~ ^[0-9]+$ || "$replicas" != 1 ]]; then
    echo "Unexpected topic metadata for $topic; expected replication factor 1: $describe" >&2
    exit 1
  fi

  if (( partitions > 3 )); then
    echo "$topic already has $partitions partitions; cannot safely reduce to 3." >&2
    exit 1
  fi

  if (( partitions < 3 )); then
    echo "Increasing existing $topic from $partitions to 3 partitions (no deletion)."

    "$cli" --bootstrap-server "$broker" --alter \
      --topic "$topic" --partitions 3

    # Only describe again if the configuration was changed.
    describe=$("$cli" --bootstrap-server "$broker" --describe --topic "$topic")

    partitions=$(awk '/PartitionCount:/ {for(i=1;i<=NF;i++) if($i=="PartitionCount:"){print $(i+1);exit}}' <<< "$describe")

    replicas=$(awk '/ReplicationFactor:/ {for(i=1;i<=NF;i++) if($i=="ReplicationFactor:"){print $(i+1);exit}}' <<< "$describe")
  fi

  [[ "$partitions" == 3 && "$replicas" == 1 ]] || {
    echo "Verification failed for $topic" >&2
    exit 1
  }

  echo "Verified $topic: 3 partitions, RF=1"
}
for topic in "${topics[@]}"; do
  ensure_topic "$topic"
  ensure_topic "$topic.DLT"
done
echo "Topic initialization complete: ${#topics[@]} source topics and matching DLTs."
