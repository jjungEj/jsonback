# Excel to HTML Converter

엑셀, CSV, JSON 파일을 HTML 테이블로 변환하고 JSONL 형식으로 다운로드할 수 있는 웹 애플리케이션입니다.

## 기술 스택

### 백엔드
- Java 8
- Spring Boot 2.7.18
- H2 Database
- Apache POI (Excel 처리)
- Jackson (JSON 처리)

### 프론트엔드
- React 19.2.0
- React Scripts 5.0.1

## 프로젝트 구조

```
exceltohtml/
├── back/          # Spring Boot 백엔드
└── front/         # React 프론트엔드
```

## 기능

1. **파일 업로드**
   - .xlsx, .csv, .json 파일 지원
   - 엑셀/CSV 파일: 파일명을 제목으로 사용
   - JSON 파일: `image_filepath`에서 PNG 파일명 추출하여 제목으로 사용

2. **HTML 변환**
   - 엑셀/CSV 파일을 HTML 테이블로 변환
   - JSON 파일의 `predict` 필드 내용을 HTML로 변환

3. **HTML 편집**
   - 테이블 셀 내용 수정
   - 셀 병합 기능

4. **JSONL 다운로드**
   - 변환된 HTML을 JSONL 형식으로 다운로드
   - 여러 레코드를 선택하여 한 번에 다운로드

5. **JSONL 파일 병합**
   - 여러 JSONL 파일을 하나로 병합

## 실행 방법

### 백엔드 실행

```bash
cd back
mvn clean install
mvn spring-boot:run
```

백엔드는 `http://localhost:8080`에서 실행됩니다.

### 프론트엔드 실행

```bash
cd front
npm install
npm start
```

프론트엔드는 `http://localhost:3000`에서 실행됩니다.

## 프론트엔드 테이블 스타일 가이드

엑셀에서 변환된 HTML은 병합된 셀과 인라인 스타일을 포함하지만, 전역 CSS가 덮어쓰면 표 구조가 흐트러질 수 있습니다. 전용 래퍼 클래스를 만들고 기본 레이아웃 속성을 다시 지정해 주세요.

```css
.excel-preview {
  overflow-x: auto;
}

.excel-preview table {
  border-collapse: collapse;
  table-layout: fixed;
  width: 100%;
  min-width: 320px;
  background: #fff;
}

.excel-preview td {
  min-width: 40px;
  word-break: break-word;
}

@media (max-width: 768px) {
  .excel-preview td {
    font-size: 12px;
    padding: 2px;
  }
}
```

React에서는 변환된 HTML을 다음과 같이 감싸서 렌더링하면 됩니다.

```jsx
<div className="excel-preview" dangerouslySetInnerHTML={{ __html: html }} />
```

## API 엔드포인트

- `POST /api/files/upload` - 파일 업로드
- `GET /api/files/records` - 모든 레코드 조회
- `GET /api/files/records/{id}` - 특정 레코드 조회
- `PUT /api/files/update-html` - HTML 내용 업데이트
- `POST /api/files/download-jsonl` - JSONL 다운로드
- `POST /api/files/merge-jsonl` - JSONL 파일 병합

## 데이터베이스

H2 데이터베이스를 사용하며, 애플리케이션 실행 시 자동으로 생성됩니다.
H2 콘솔: `http://localhost:8080/h2-console`

## 주의사항

- JSON 파일의 `predict` 필드가 HTML 형식이 아닌 경우, 텍스트를 HTML로 변환합니다.
- JSON 파일의 `image_filepath`에서 PNG 파일명을 추출하여 제목으로 사용합니다.
- 파일 업로드 최대 크기: 50MB

