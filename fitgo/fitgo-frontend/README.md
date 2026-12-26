# fitgo-frontend · Vue 3 + TS + Vite

- 页面按三角色路由分区 `/student`、`/coach`、`/admin`，登录后由后端下发角色与菜单，前端动态注册路由。
- `views/` 四组视图对应 P-01～P-20；`api/` 按 M 编号分文件，路径对齐 API-01～30。
- `types/errorCode.ts` 与后端 `common.exception.ErrorCode` 逐项对应，**禁止硬编码提示字符串**。
- `utils/request.ts` 统一注入 Authorization 与 X-Trace-Id；40101／40102 清令牌跳登录，40901／40303 展示占位。
- 视觉基线：极简风格，白底、单一靛蓝 `#4F46E5`、无侧边栏、弱化边框、加大留白（对应交付文档「简洁UI版」原型）。

```bash
npm install
npm run dev       # http://localhost:5173
npm run build     # 产出 dist/，由根 docker-compose 挂载到 Nginx
```

批次 0 的 20 个视图为**契约占位页**（标注 P 编号、角色、对应 FR／API），批次 4 按 `交付文档/实验六图片/` 的定稿原型实现。
