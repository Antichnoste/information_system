#!/usr/bin/env bash
set -euo pipefail

wildfly_dir="$RUNNER_TEMP/wildfly-$WILDFLY_VERSION"
jmeter="$RUNNER_TEMP/apache-jmeter-$JMETER_VERSION/bin/jmeter"
jdbc_jar="$RUNNER_TEMP/postgresql-$POSTGRES_JDBC_VERSION.jar"
results_dir="$PWD/build/jmeter"
deployments="$wildfly_dir/standalone/deployments"
api_url=http://127.0.0.1:8080/api
mkdir -p "$results_dir"

cat > "$RUNNER_TEMP/humanity.cli" <<EOF
embed-server --server-config=standalone.xml
module add --name=org.postgresql --resources="$jdbc_jar" --dependencies=java.se,jakarta.transaction.api
/subsystem=datasources/jdbc-driver=postgresql:add(driver-name=postgresql,driver-module-name=org.postgresql,driver-class-name=org.postgresql.Driver)
data-source add --name=HumanityDS --jndi-name=java:/jdbc/HumanityDS --driver-name=postgresql --connection-url=jdbc:postgresql://127.0.0.1:$POSTGRES_PORT/humanity --user-name=humanity --password=humanity --jta=true
stop-embedded-server
EOF
"$wildfly_dir/bin/jboss-cli.sh" --file="$RUNNER_TEMP/humanity.cli"
cp build/libs/ROOT.war "$deployments/ROOT.war"
LAUNCH_JBOSS_IN_BACKGROUND=true "$wildfly_dir/bin/standalone.sh" -b 127.0.0.1 > "$results_dir/wildfly.log" 2>&1 &
wildfly_pid=$!

stop_wildfly() {
    kill "$wildfly_pid" 2>/dev/null || true
    wait "$wildfly_pid" 2>/dev/null || true
}
trap stop_wildfly EXIT

for ((attempt = 0; attempt < 90; attempt++)); do
    if [[ -f "$deployments/ROOT.war.deployed" ]]; then
        break
    fi
    if [[ -f "$deployments/ROOT.war.failed" ]] || ! kill -0 "$wildfly_pid" 2>/dev/null; then
        break
    fi
    sleep 1
done
if [[ ! -f "$deployments/ROOT.war.deployed" ]]; then
    tail -n 100 "$results_dir/wildfly.log" >&2
    exit 1
fi

users_file="$RUNNER_TEMP/humanity-users.csv"
cookie_file="$RUNNER_TEMP/humanity-session.cookies"
password=$(openssl rand -hex 16)
printf 'jmeter-one,%s\njmeter-two,%s\n' "$password" "$password" > "$users_file"

post_json() {
    local path=$1 payload=$2
    shift 2
    curl --fail-with-body --silent --show-error --max-time 15 \
        --header 'Content-Type: application/json' --data "$payload" "$@" "$api_url/$path"
}

for username in jmeter-one jmeter-two; do
    post_json auth/register "$(jq -nc --arg username "$username" --arg password "$password" \
        '{username: $username, password: $password}')" > /dev/null
done
post_json auth/login "$(jq -nc --arg password "$password" \
    '{username: "jmeter-one", password: $password}')" --cookie-jar "$cookie_file" > /dev/null

coordinates=$(post_json coordinates '{"x":1,"y":1}' --cookie "$cookie_file")
coordinates_id=$(jq -er '.id' <<< "$coordinates")
human_payload=$(jq -nc --argjson coordinatesId "$coordinates_id" \
    '{name: "JMeter fixture", coordinatesId: $coordinatesId, realHero: true, hasToothpick: false,
      impactSpeed: 1, soundtrackName: "JMeter", weaponType: "PISTOL"}')
human=$(post_json humans "$human_payload" --cookie "$cookie_file")
human_id=$(jq -er '.id' <<< "$human")
human_version=$(jq -er '.version' <<< "$human")

"$jmeter" -n -t scripts/jmeter/concurrency.jmx \
    -l "$results_dir/run.jtl" -j "$results_dir/jmeter.log" \
    -Jjmeter.save.saveservice.output_format=csv -Jjmeter.save.saveservice.print_field_names=true \
    "-JusersFile=$users_file" "-JimportFile=$PWD/examples/import-valid.json" \
    "-JcoordinatesId=$coordinates_id" "-JhumanId=$human_id" "-JhumanVersion=$human_version" \
    -JpointX=2
