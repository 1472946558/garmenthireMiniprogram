# T01.6-A API 实际结果

环境：Docker Compose `backend-dev`，地址 `http://127.0.0.1:18085`，数据库 `garment_recruit_dev`。

- `GET /api/v1/filter-dictionaries?categoryCode=RECRUIT`：HTTP 200，返回职位 8 项。
- `GET /api/v1/filter-dictionaries?categoryCode=OUTSOURCE`：HTTP 200，返回外发 7 项。
- `GET /api/v1/filter-dictionaries?categoryCode=RENT_TRANSFER`：HTTP 200，返回转让 3 项。
- `GET /api/v1/posts?siteId=2&categoryCode=RECRUIT&filterOptionId=1&page=1&pageSize=3`：HTTP 200，返回 3 条，total=5，hasMore=true。

requestId、电话号码等敏感或易变字段未写入此证据文件。
