export type Tone = "ok" | "warning" | "danger" | "info" | "muted";

export interface EnumValue {
  value: string;
  label: string;
  tone: Tone;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface Me {
  id: number;
  username: string;
  fullName: string | null;
  email: string;
  avatarUrl: string | null;
  role: string | null;
  roleName: string | null;
  firstLogin: boolean;
  permissions: string[];
}

export interface UserRef {
  id: number;
  username: string;
  fullName: string | null;
}

export interface WarehouseType {
  id: number;
  name: string;
  description: string | null;
  active: boolean;
  warehouseCount: number;
}

export interface WarehouseRef {
  id: number;
  code: string;
  name: string;
}

export interface Warehouse {
  id: number;
  code: string;
  name: string;
  typeId: number;
  typeName: string;
  area: number | null;
  keeper: UserRef | null;
  province: string | null;
  ward: string | null;
  address: string | null;
  fullAddress: string | null;
  locationCode: string;
  qrContent: string;
  note: string | null;
}

export interface ProductRef {
  id: number;
  productCode: string;
  name: string;
  unit: string | null;
  lotManaged: boolean;
  active: boolean;
}

export interface StockRow {
  id: number;
  warehouse: WarehouseRef;
  product: ProductRef | null;
  onHand: number;
  minQty: number;
  maxQty: number;
  status: EnumValue;
}

export interface WarehouseDetail {
  warehouse: Warehouse;
  stock: StockRow[];
  totalOnHand: number;
  alertRows: number;
  canDelete: boolean;
}

export interface StockSummary {
  totalOnHand: number;
  warehouseCount: number;
  worstStatus: EnumValue | null;
}

export interface Product {
  id: number;
  productCode: string;
  name: string;
  category: string | null;
  description: string | null;
  imageUrl: string | null;
  unitPrice: number;
  active: boolean;
  createdAt: string;
  unit: string | null;
  productKind: string | null;
  productKindLabel: string | null;
  lotManaged: boolean;
  barcode: string;
  stock: StockSummary | null;
}

export interface WarehouseLimit {
  warehouseId: number | null;
  minQty: number | string;
  maxQty: number | string;
}

export interface ProductDetail {
  product: Product;
  stock: StockRow[];
  totalOnHand: number;
  warehouses: WarehouseLimit[];
}

export interface ProductMeta {
  categories: string[];
  kinds: { value: string; label: string }[];
}

export interface ProductInput {
  productCode: string;
  name: string;
  category: string;
  description: string;
  unitPrice: number | string;
  active: boolean;
  unit: string;
  productKind: string;
  lotManaged: boolean;
  barcode: string;
  warehouses: WarehouseLimit[];
}

export interface LotItem {
  id: number;
  product: ProductRef;
  declaredQty: number;
  qtyIn: number;
  qtyOut: number;
  onHand: number;
  mfgDate: string | null;
  expDate: string | null;
  note: string | null;
  locked: boolean;
  status: EnumValue;
}

export interface Lot {
  id: number;
  code: string;
  warehouse: WarehouseRef;
  source: "OPENING" | "MANUAL" | "PURCHASE" | "INTERNAL";
  sourceLabel: string;
  receivedDate: string | null;
  qrContent: string;
  note: string | null;
  createdBy: string | null;
  createdAt: string;
  items: LotItem[];
}

export interface Movement {
  id: number;
  createdAt: string;
  productCode: string;
  type: string;
  typeLabel: string;
  quantity: number;
  note: string | null;
  createdBy: string | null;
}

export interface LotList {
  lots: Lot[];
  nearExpiryDays: number;
  countNear: number;
  countExpired: number;
  countWaiting: number;
}

export interface LotDetail {
  lot: Lot;
  movements: Movement[];
  canDelete: boolean;
}

export interface LotItemInput {
  id: number | null;
  productId: number | string | null;
  declaredQty: number | string;
  mfgDate: string;
  expDate: string;
  note: string;
  locked?: boolean;
}

export interface LotInput {
  warehouseId: number;
  opening: boolean;
  receivedDate: string;
  note: string;
  items: LotItemInput[];
}

export interface ImportResult {
  savedCount: number;
  errors: string[];
}

export interface WarehouseInput {
  code: string;
  name: string;
  typeId: number | string;
  area: number | string;
  keeperId: number | string;
  province: string;
  ward: string;
  address: string;
  note: string;
}

export const LOT_ITEM_STATUSES: { value: string; label: string }[] = [
  { value: "CHO_NHAP", label: "Chờ nhập kho" },
  { value: "CON_HAN", label: "Còn hạn" },
  { value: "CAN_HAN", label: "Cận hạn" },
  { value: "DA_HET_HAN", label: "Đã hết hạn" },
  { value: "DA_XUAT_HET", label: "Đã xuất hết" },
];
