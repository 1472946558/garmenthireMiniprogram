# Git 版本提交命令记录

## 目标仓库

`https://github.com/1472946558/garmenthireMiniprogram.git`

## 实际执行

```text
git init -b main
git add -A
git commit -m "feat: establish garment recruit app v0.1.0"
git remote add origin https://github.com/1472946558/garmenthireMiniprogram.git
git tag -a v0.1.0 -m "garment recruit app v0.1.0"
git push -u origin main
git push origin v0.1.0
```

## 结果

```text
[main (root-commit) 1e9ef90] feat: establish garment recruit app v0.1.0
new branch main -> main
new tag v0.1.0 -> v0.1.0
```
