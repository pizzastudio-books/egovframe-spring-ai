-- 6장 — pgvector 초기화 스크립트
-- pgvector 확장과 Spring AI에서 기대하는 hstore도 함께 활성화한다.
-- Spring AI 1.0.x의 pgvector 스타터는 initialize-schema=true일 때
-- minwon_documents 테이블과 HNSW 인덱스를 자동 생성한다.
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
