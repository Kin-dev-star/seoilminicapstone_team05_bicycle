#!/bin/sh
# 서버 API 통합 테스트 (MySQL 없이 SQLite로 흉내). 저장소 루트의 server/MainServer 에서 실행:  sh test/run_api_test.sh
# 필요: JDK 17+, python3. 실제 MySQL 서버·카카오 키는 건드리지 않음 (포트 18099, test_run/ 폴더만 사용).
set -e
cd "$(dirname "$0")/.."
rm -rf test_run && mkdir -p test_run/classes test_run/res
javac -encoding UTF-8 -Xlint:none -d test_run/classes $(find src -name "*.java" ! -name module-info.java) -cp lib/mysql-connector-j-26.7.0.jar
javac -encoding UTF-8 -Xlint:none -d test_run/classes -cp test_run/classes test/fake/PyDriver.java
mkdir -p test_run/classes/META-INF/services && echo fake.PyDriver > test_run/classes/META-INF/services/java.sql.Driver
cp src/res/output.txt test_run/res/ 2>/dev/null || true
printf 'server.port=18099\ndb.url=jdbc:pysqlite:%s/test_run/test.db\ndb.user=x\ndb.password=x\nkakao.appId=1\n' "$(pwd)" > test_run/server.properties
(cd test_run && java -Dbridge="$(pwd)/../test/sqlite_bridge.py" -cp classes:../lib/mysql-connector-j-26.7.0.jar com.server.Main > server.log 2>&1 &)
sleep 5
TEST_DB=test_run/test.db python3 test/api_test.py
pkill -f "bridge=.*sqlite_bridge.py" || true
