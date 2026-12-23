#!/bin/sh
set -e
curl -s -X PUT "http://elasticsearch:9200/_index_template/lms-logs" \
  -H "Content-Type: application/json" \
  -d '{"index_patterns":["lms-logs-*"],"priority":200,"template":{"settings":{"number_of_replicas":0}}}'
echo
until curl -s http://kibana:5601/api/status | grep -q '"level":"available"'; do
  echo "waiting for kibana"
  sleep 5
done
curl -s -X POST "http://kibana:5601/api/saved_objects/_import?overwrite=true" \
  -H "kbn-xsrf: true" \
  -F "file=@/setup/saved-objects.ndjson"
echo
echo "kibana saved objects imported"
