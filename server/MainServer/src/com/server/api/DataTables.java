package com.server.api;

import com.server.Context;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 제보·주행기록·즐겨찾기 테이블을 서버 시작 시 자동으로 만듦 (2026-12-12).
 * sql/backend_tables_20261202.sql 과 같은 정의. 이미 있으면 그대로 둠 (IF NOT EXISTS).
 * kakao_user 를 참조하므로 AuthService.ensureTables() 다음에 호출해야 함.
 */
final class DataTables {
    private DataTables() {}

    static void ensure(Context context) throws SQLException {
        try (Connection c = context.sqlConnector_CreateConnection(0); Statement st = c.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS hazard_report ("
                    + "id VARCHAR(40) PRIMARY KEY,"
                    + "kakao_id BIGINT NOT NULL,"
                    + "title VARCHAR(100) NOT NULL,"
                    + "content TEXT NOT NULL,"
                    + "place_name VARCHAR(200) NOT NULL DEFAULT '',"
                    + "latitude DOUBLE NULL,"
                    + "longitude DOUBLE NULL,"
                    + "author_nickname VARCHAR(100) NOT NULL DEFAULT '',"
                    + "created_at BIGINT NOT NULL,"
                    + "INDEX idx_report_created (created_at),"
                    + "CONSTRAINT fk_report_user FOREIGN KEY (kakao_id) REFERENCES kakao_user(kakao_id) ON DELETE CASCADE"
                    + ") DEFAULT CHARSET=utf8mb4");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS ride_record ("
                    + "id VARCHAR(40) PRIMARY KEY,"
                    + "kakao_id BIGINT NOT NULL,"
                    + "started_at BIGINT NOT NULL,"
                    + "ended_at BIGINT NOT NULL,"
                    + "distance_m INT NOT NULL DEFAULT 0,"
                    + "duration_s INT NOT NULL DEFAULT 0,"
                    + "origin_name VARCHAR(200) NOT NULL DEFAULT '',"
                    + "destination_name VARCHAR(200) NOT NULL DEFAULT '',"
                    + "route_mode INT NOT NULL DEFAULT 2,"
                    + "arrived BOOLEAN NOT NULL DEFAULT FALSE,"
                    + "hazard_zones_passed INT NOT NULL DEFAULT 0,"
                    + "INDEX idx_ride_user_time (kakao_id, started_at),"
                    + "CONSTRAINT fk_ride_user FOREIGN KEY (kakao_id) REFERENCES kakao_user(kakao_id) ON DELETE CASCADE"
                    + ") DEFAULT CHARSET=utf8mb4");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS favorite_place ("
                    + "id VARCHAR(40) PRIMARY KEY,"
                    + "kakao_id BIGINT NOT NULL,"
                    + "type VARCHAR(10) NOT NULL,"
                    + "label VARCHAR(50) NOT NULL DEFAULT '',"
                    + "place_name VARCHAR(200) NOT NULL DEFAULT '',"
                    + "address VARCHAR(300) NOT NULL DEFAULT '',"
                    + "latitude DOUBLE NOT NULL,"
                    + "longitude DOUBLE NOT NULL,"
                    + "INDEX idx_fav_user (kakao_id),"
                    + "CONSTRAINT fk_fav_user FOREIGN KEY (kakao_id) REFERENCES kakao_user(kakao_id) ON DELETE CASCADE"
                    + ") DEFAULT CHARSET=utf8mb4");
        }
    }
}
