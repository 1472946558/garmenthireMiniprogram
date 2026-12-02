# FIX-01.3 核心 API 脱敏记录

基址：`http://127.0.0.1:18085/api/v1`

```text
GET /categories
HTTP 200
code=0; names=招工,出租/转让,裁片外发,寻找货源,简历库,商业推广

GET /sites
HTTP 200
code=0; publicGroups=5; activeChildSites=28; testSite=hidden

GET /posts?siteId=2&page=1&pageSize=20
HTTP 200
code=0; total=30; page=1; pageSize=20; hasMore=true; firstSiteId=2; firstSiteName=海珠区

GET /posts?siteId=3&page=1&pageSize=20
HTTP 200
code=0; total=30; firstSiteId=3; firstSiteName=番禺区

GET /posts?siteId=2&page=2&pageSize=20
HTTP 200
code=0; total=30; page=2; hasMore=false; firstId=2634; lastId=2886
```

微信开发者工具 Console 同时记录了实际 URL、HTTP 200、业务 code=0 和 requestId。
