/**
 * Menu toàn ứng dụng, cùng quyền với sidebar Thymeleaf (layouts/sidebar.html).
 * `to` = màn đã chuyển sang React; `legacy` = màn còn ở Thymeleaf, mở trên backend cho đến khi được chuyển.
 */
export interface MenuLink {
  label: string;
  roles: string[];
  to?: string;
  legacy?: string;
}

export interface MenuGroup {
  label: string;
  icon: string;
  roles: string[];
  links: MenuLink[];
}

const ALL_STAFF = ["ADMIN", "ADMIN_OFFICER", "ADMINOFFICER", "SALES", "MARKETING", "SALES_MANAGER", "MANAGER", "ACCOUNTANT", "DIRECTOR"];
const CRM = ["MARKETING", "SALES", "MANAGER", "SALES_MANAGER", "ADMIN", "ADMIN_OFFICER", "ADMINOFFICER", "ACCOUNTANT", "DIRECTOR"];
const INVENTRA = ["SALES", "SALES_MANAGER", "MANAGER", "ADMIN", "DIRECTOR", "ACCOUNTANT", "PURCHASING", "WAREHOUSE_KEEPER", "WAREHOUSE_MANAGER"];

export const MENU: MenuGroup[] = [
  {
    label: "Tổng quan",
    icon: "fa-gauge-high",
    roles: ALL_STAFF,
    links: [{ label: "Bảng điều khiển", roles: ALL_STAFF, legacy: "/dashboard" }],
  },
  {
    label: "Hàng hoá & kho",
    icon: "fa-boxes-stacked",
    roles: INVENTRA,
    links: [
      { label: "Hàng hoá", roles: INVENTRA, to: "/products" },
      { label: "Kho", roles: INVENTRA, to: "/inventra/warehouses" },
      { label: "Lô hàng", roles: INVENTRA, to: "/inventra/lots" },
    ],
  },
  {
    label: "CRM",
    icon: "fa-address-book",
    roles: CRM,
    links: [
      { label: "Hồ sơ khách hàng", roles: CRM, legacy: "/customers" },
      { label: "Lịch sử tương tác", roles: CRM, legacy: "/customer-activities" },
      { label: "Khách hàng tiềm năng", roles: ["MARKETING", "SALES_MANAGER", "MANAGER", "ADMIN"], legacy: "/customer" },
      { label: "Lịch hẹn", roles: ["MARKETING", "SALES", "MANAGER", "SALES_MANAGER", "ADMIN"], legacy: "/appointments" },
      { label: "Thông báo", roles: ["MARKETING", "SALES", "MANAGER", "SALES_MANAGER", "ADMIN", "ADMIN_OFFICER", "ADMINOFFICER"], legacy: "/notifications" },
    ],
  },
  {
    label: "Bán hàng",
    icon: "fa-chart-bar",
    roles: CRM,
    links: [
      { label: "Quy trình bán hàng", roles: ["SALES", "MANAGER", "SALES_MANAGER", "ADMIN"], legacy: "/pipeline" },
      { label: "Hợp đồng", roles: ["SALES", "MANAGER", "SALES_MANAGER", "ADMIN", "ADMIN_OFFICER", "ADMINOFFICER", "ACCOUNTANT", "DIRECTOR"], legacy: "/contracts" },
      { label: "Target doanh số", roles: ["SALES_MANAGER", "MANAGER", "ADMIN"], legacy: "/sales-targets" },
      { label: "Target của tôi", roles: ["SALES"], legacy: "/sales-targets/me" },
      { label: "Hoá đơn", roles: ["ACCOUNTANT", "ADMIN"], legacy: "/invoices" },
      { label: "Báo cáo doanh số", roles: ALL_STAFF, legacy: "/reports/sales" },
    ],
  },
  {
    label: "Quản trị",
    icon: "fa-shield-halved",
    roles: ["ADMIN", "ADMIN_OFFICER", "ADMINOFFICER"],
    links: [
      { label: "Quy tắc nghiệp vụ", roles: ["ADMIN", "ADMIN_OFFICER", "ADMINOFFICER"], legacy: "/business-rules" },
      { label: "Nhân viên", roles: ["ADMIN"], legacy: "/users" },
      { label: "Vai trò", roles: ["ADMIN"], legacy: "/roles" },
      { label: "Phòng ban", roles: ["ADMIN", "ADMIN_OFFICER", "ADMINOFFICER"], legacy: "/departments" },
    ],
  },
];

/** Trang mở đầu sau khi đăng nhập. */
export function homePathFor(role: string | null | undefined) {
  return role && INVENTRA.includes(role) ? "/inventra/warehouses" : "/products";
}
