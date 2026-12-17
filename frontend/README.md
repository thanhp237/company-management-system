# CompanyMS – Frontend (React)

React 18 + TypeScript + Vite. Gọi backend Spring Boot qua REST (`/api/**`) bằng JWT.

## Chạy khi phát triển

1. Chạy backend (cổng 8080). Trong `application.properties`, `app.cors.allowed-origins` phải có `http://localhost:5173`.
2. Tạo file `.env.local` từ `.env.example` nếu backend không ở `http://localhost:8080`.
3. Cài và chạy:

```bash
npm install
npm run dev
```

Mở http://localhost:5173 và đăng nhập bằng tài khoản của hệ thống.

## Build và triển khai

```bash
npm run build
```

Thư mục `dist/` là site tĩnh: đưa lên Nginx, Vercel, Netlify... và cấu hình fallback mọi đường dẫn về `index.html` (SPA).
Khi build, đặt `VITE_API_BASE_URL` là địa chỉ backend thật. Thêm domain của frontend vào `app.cors.allowed-origins` của backend (nhiều domain cách nhau bằng dấu phẩy).

## Phạm vi đợt 1

- Đăng nhập JWT (access + refresh tự làm mới), menu theo vai trò.
- Hàng hoá & kho: hàng hoá, kho, loại kho, import kho Excel, lô hàng, tồn đầu kỳ, ngưỡng Min/Max, in tem mã vạch/QR.
- Các nhóm menu khác (Tổng quan, CRM, Bán hàng, Quản trị) vẫn mở trang Thymeleaf cũ (`VITE_LEGACY_BASE_URL`) cho tới khi được chuyển sang React.
