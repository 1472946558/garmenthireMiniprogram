# T01.6-A API 实际结果

环境：Docker Compose `backend-dev`，地址 `http://127.0.0.1:18085`，数据库 `garment_recruit_dev`。

- `GET /api/v1/filter-dictionaries?categoryCode=RECRUIT`：HTTP 200，返回职位 8 项。
- `GET /api/v1/filter-dictionaries?categoryCode=OUTSOURCE`：HTTP 200，返回外发 7 项。
- `GET /api/v1/filter-dictionaries?categoryCode=RENT_TRANSFER`：HTTP 200，返回转让 3 项。
- `GET /api/v1/posts?siteId=2&categoryCode=RECRUIT&filterOptionId=1&page=1&pageSize=3`：HTTP 200，返回 3 条，total=5，hasMore=true。
- `GET /api/v1/sites/2/children`：HTTP 200，返回海珠三级业务区域，包含凤阳、康乐、鹭江。
- `GET /api/v1/posts?siteId=2&subSiteId=1012&categoryCode=RECRUIT&filterOptionId=1&page=1&pageSize=3`：HTTP 200，返回凤阳平车信息。
- `GET /api/v1/posts?siteId=3&subSiteId=1031&categoryCode=OUTSOURCE&filterOptionId=17&page=1&pageSize=3`：HTTP 200，返回南村牛仔外发信息。
- `GET /api/v1/posts?siteId=33&categoryCode=RENT_TRANSFER&page=1&pageSize=3`：HTTP 200，返回白云区范围内出租/转让信息。

requestId、电话号码等敏感或易变字段未写入此证据文件。
