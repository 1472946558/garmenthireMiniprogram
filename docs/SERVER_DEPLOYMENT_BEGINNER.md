# 域名解析 + 服务器部署小白教程

> 适用：服务器已买、域名已备案，准备把衣衣服装圈后端放上去。
>
> 结论：**要做域名解析，而且必须先做。** 域名解析就是把域名指向服务器公网 IP；没有它，HTTPS 证书申请不了，微信小程序也访问不了。

---

## 0. 先分清两件事

| 事情 | 作用 |
|---|---|
| ICP 备案 | 法律/接入资质，证明这个域名可以在大陆服务器提供网站服务 |
| 域名解析（DNS） | 把 `api.你的域名.com` 指向你的服务器公网 IP |

备案好了，不等于解析好了。**备案 + 解析 + HTTPS 三件事都要做。**

---

## 1. 先准备 3 个信息

1. 你的**域名**，例如 `fuzhuangxinxi.com`
2. 服务器的**公网 IPv4**（不是内网 IP）
3. 服务器登录方式（SSH 账号/密码或密钥）

建议 API 用子域名：

```text
api.fuzhuangxinxi.com
```

不要直接用根域名，后面图片、管理后台、CDN 更好分。

---

## 2. 添加域名解析（A 记录）

### 腾讯云（DNSPod）

控制台 → 域名与网站 → DNS 解析 DNSPod → 我的域名 → 解析 → 添加记录。

### 阿里云

控制台 → 云解析 DNS → 域名解析 → 解析设置 → 添加记录。

### 记录怎么填

| 字段 | 填什么 |
|---|---|
| 主机记录 | `api` |
| 记录类型 | `A` |
| 记录值 | 服务器公网 IPv4 |
| TTL | 600（10 分钟） |

如果要根域名也能访问：

| 主机记录 | 类型 | 记录值 |
|---|---|---|
| `@` | A | 服务器公网 IPv4 |

如果要 `www`：

| 主机记录 | 类型 | 记录值 |
|---|---|---|
| `www` | A | 服务器公网 IPv4 |

> 不要用 CNAME 指向 IP；API 用 A 记录。  
> 不要把记录值填成服务器内网 IP。

### 验证解析

在电脑上执行：

```bash
ping api.fuzhuangxinxi.com
nslookup api.fuzhuangxinxi.com
```

返回的 IP 是你的服务器公网 IP，就说明解析生效。  
刚添加可能要等 5–30 分钟，最长 24 小时。

---

## 3. 打开服务器端口

到云服务器控制台的**安全组/防火墙**放行：

| 端口 | 用途 |
|---|---|
| 22 | SSH 登录 |
| 80 | HTTP（Caddy 申请证书/跳转） |
| 443 | HTTPS |

**不要**对公网开放：

- 8080（后端）
- 3306（MySQL）

如果服务器开了系统防火墙：

```bash
sudo ufw allow 22/tcp
sudo ufw allow 80/tcp
sudo ufw allow 443/tcp
sudo ufw enable
```

---

## 4. 登录服务器，安装 Docker

以 Ubuntu 22.04/24.04 为例：

```bash
ssh root@你的服务器公网IP
```

安装 Docker：

```bash
curl -fsSL https://get.docker.com | sh
systemctl enable --now docker
docker --version
docker compose version
```

如果 `docker compose version` 不存在，安装 compose 插件：

```bash
apt install -y docker-compose-plugin
```

### 如果你的系统是 Alibaba Cloud Linux 3

`get.docker.com` 不支持 `alinux`，会报：

```text
ERROR: Unsupported distribution 'alinux'
```

用阿里云官方方式安装：

```bash
rm -f /etc/yum.repos.d/docker*.repo
wget -O /etc/yum.repos.d/docker-ce.repo \
  http://mirrors.cloud.aliyuncs.com/docker-ce/linux/centos/docker-ce.repo
sed -i 's|https://mirrors.aliyun.com|http://mirrors.cloud.aliyuncs.com|g' \
  /etc/yum.repos.d/docker-ce.repo
dnf -y install dnf-plugin-releasever-adapter --repo alinux3-plus
dnf -y install docker-ce docker-ce-cli containerd.io \
  docker-buildx-plugin docker-compose-plugin
systemctl start docker
systemctl enable docker
docker --version
docker compose version
```

先确认版本：

```bash
cat /etc/os-release
```

如果是 Alibaba Cloud Linux 2，把 `alinux3-plus` 换成 `plus`，并参考阿里云对应版本文档。

---

## 5. 把代码放到服务器

```bash
mkdir -p /opt/garment
cd /opt/garment
git clone -b fix/mysql-production-foundation \
  https://github.com/1472946558/garmenthireMiniprogram.git .
```

如果服务器不能访问 GitHub，就在本地打包上传：

```bash
# 本地
tar --exclude=node_modules --exclude=server/target -czf garment.tar.gz .
# 上传
scp garment.tar.gz root@服务器IP:/opt/garment/
# 服务器
cd /opt/garment && tar -xzf garment.tar.gz
```

---

## 6. 配置生产环境变量

```bash
cd /opt/garment
cp deploy/env.prod.example deploy/env.prod
chmod 600 deploy/env.prod
nano deploy/env.prod
```

至少改这些：

```text
DOMAIN=api.fuzhuangxinxi.com

MYSQL_DATABASE=garment_recruit
MYSQL_USER=garment
MYSQL_PASSWORD=换成长随机密码
MYSQL_ROOT_PASSWORD=换成长随机密码

JWT_SECRET=换成长随机字符串
ADMIN_USERNAME=admin
ADMIN_PASSWORD=换成强密码
OPS_USERNAME=ops
OPS_PASSWORD=换成强密码

WECHAT_APP_ID=wx2b9bf1886c514bb0
WECHAT_APP_SECRET=你的AppSecret

MONETIZATION_ENABLED=false
```

生成随机密码：

```bash
openssl rand -base64 48
```

注意：

- `DOMAIN` 不要带 `https://`，只写 `api.fuzhuangxinxi.com`
- `WECHAT_APP_SECRET` 不要发群、不要提交 Git
- `MONETIZATION_ENABLED=false` 是首期免费

---

## 7. 启动生产环境

```bash
cd /opt/garment
docker compose -f deploy/docker-compose.prod.yml \
  --env-file deploy/env.prod up -d --build
```

查看状态：

```bash
docker compose -f deploy/docker-compose.prod.yml \
  --env-file deploy/env.prod ps
```

查看后端日志：

```bash
docker compose -f deploy/docker-compose.prod.yml \
  --env-file deploy/env.prod logs -f backend
```

看到：

```text
Started GarmentRecruitApplication
```

就说明后端起来了。

---

## 8. HTTPS 证书

部署文件里的 **Caddy** 会自动申请 Let's Encrypt 免费证书，不需要手动下载证书。

前提：

- 域名已经解析到服务器 IP
- 安全组 80/443 已开放
- 服务器能访问外网

验证：

```bash
curl -I https://api.fuzhuangxinxi.com/actuator/health
```

期望：

```text
HTTP/2 200
```

如果证书失败：

```bash
docker compose -f deploy/docker-compose.prod.yml \
  --env-file deploy/env.prod logs caddy
```

常见原因：

- DNS 还没生效
- 80/443 被安全组挡住
- 域名解析到了旧 IP
- 域名没有备案/接入备案

---

## 9. 管理后台

浏览器打开：

```text
https://api.fuzhuangxinxi.com/admin/
```

用 `deploy/env.prod` 里的 `ADMIN_USERNAME/ADMIN_PASSWORD` 登录。

第一次启动会自动建管理员账号；不要把默认 `admin123` 用到生产。

---

## 10. 微信小程序后台配置

登录 `https://mp.weixin.qq.com`：

开发管理 → 开发设置 → 服务器域名：

| 类型 | 填什么 |
|---|---|
| request 合法域名 | `https://api.fuzhuangxinxi.com` |
| uploadFile 合法域名 | `https://api.fuzhuangxinxi.com` |
| downloadFile 合法域名 | `https://api.fuzhuangxinxi.com`（图片/视频以后换 CDN 再加） |

注意：

- 只能填 HTTPS 域名
- 不能填 IP、不能带端口
- 域名必须已备案
- 如果服务器和备案不在同一云厂商，可能需要在服务器厂商做“接入备案”

---

## 11. 小程序代码切生产

修改 `config/api.ts`：

```ts
export const API_ENV: ApiEnvironment = 'production'

const API_BASE_URLS = {
  local: 'http://127.0.0.1:18085/api/v1',
  lan: 'http://192.168.x.x:18085/api/v1',
  production: 'https://api.fuzhuangxinxi.com/api/v1'
}
```

然后：

1. 微信开发者工具重新编译
2. 真机预览/体验版测试
3. 测试通过后再上传代码、提交审核

> 之前的 `config/api.ts` 是局域网内测配置，不能提审。

---

## 12. 上线前验证

在服务器上：

```bash
curl -fsS https://api.fuzhuangxinxi.com/actuator/health
```

浏览器：

```text
https://api.fuzhuangxinxi.com/api/v1/categories
https://api.fuzhuangxinxi.com/admin/
```

小程序真机：

- 首页信息流正常
- 微信登录
- 手机号绑定
- 发布信息
- 我的发布查看
- 后台审核
- 客服页/认证页

---

## 13. 备份

MySQL 在 Docker 卷里，必须做备份。

手动备份：

```bash
cd /opt/garment
docker compose -f deploy/docker-compose.prod.yml \
  --env-file deploy/env.prod exec -T mysql \
  sh -c 'exec mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction "$MYSQL_DATABASE"' \
  > backup-$(date +%F).sql
```

建议：

- 每天自动备份
- 备份文件传到另一个云盘/对象存储
- 每周做一次恢复演练

---

## 14. 以后更新代码

```bash
cd /opt/garment
git pull origin fix/mysql-production-foundation
docker compose -f deploy/docker-compose.prod.yml \
  --env-file deploy/env.prod up -d --build
```

数据库迁移会在后端启动时自动执行。

---

## 15. 常见问题

### 域名 ping 不通

- A 记录填错
- 填了内网 IP
- DNS 还没生效
- 域名被拦截/未备案

### HTTPS 打不开

- 80/443 安全组没开
- Caddy 日志报 ACME 失败
- DNS 没指向当前服务器

### 502 Bad Gateway

- 后端没起来
- 数据库连不上
- 看 `logs backend`

### 管理后台 404

- 访问的是 `/admin/`，不是 `/admin`
- 后端没起来

### 小程序请求失败

- 微信后台没配 request 域名
- `config/api.ts` 还是 local/lan
- HTTPS 证书无效
- 域名未备案

---

## 16. 一句话流程

```text
买域名 → 备案 → DNS A 记录 → 开 80/443 → 装 Docker → 传代码
→ 配 .env.prod → docker compose up → Caddy 自动 HTTPS
→ 微信后台配域名 → 小程序切 production → 真机验收 → 提审
```

需要我直接按你的域名/服务器生成一份填好域名的部署命令，把域名和服务器系统告诉我即可；**不要把服务器密码、AppSecret 发到聊天里**。
