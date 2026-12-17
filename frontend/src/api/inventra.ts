import { api, apiBlob } from "./client";
import type {
  ImportResult,
  LotDetail,
  LotInput,
  LotList,
  Lot,
  Page,
  Product,
  ProductDetail,
  ProductInput,
  ProductMeta,
  ProductRef,
  StockRow,
  UserRef,
  Warehouse,
  WarehouseDetail,
  WarehouseInput,
  WarehouseType,
} from "./types";
import { API_BASE_URL } from "../config";

const nullIfBlank = (v: unknown) => (v === "" || v === undefined ? null : v);

export const productsApi = {
  meta: () => api<ProductMeta>("/api/v1/products/meta"),
  list: (q: { keyword?: string; category?: string; status?: string; page?: number }) =>
    api<Page<Product>>("/api/v1/products", { query: q }),
  get: (id: number) => api<ProductDetail>(`/api/v1/products/${id}`),
  create: (input: ProductInput) => api<Product>("/api/v1/products", { method: "POST", body: toProductBody(input) }),
  update: (id: number, input: ProductInput) =>
    api<Product>(`/api/v1/products/${id}`, { method: "PUT", body: toProductBody(input) }),
  setActive: (id: number, active: boolean) =>
    api<Product>(`/api/v1/products/${id}/status`, { method: "PATCH", body: { active } }),
  uploadImage: (id: number, file: File) => {
    const form = new FormData();
    form.append("file", file);
    return api<Product>(`/api/v1/products/${id}/image`, { method: "POST", body: form });
  },
};

function toProductBody(input: ProductInput) {
  return {
    ...input,
    unitPrice: nullIfBlank(input.unitPrice),
    barcode: nullIfBlank(input.barcode),
    warehouses: input.warehouses
      .filter((w) => w.warehouseId)
      .map((w) => ({ warehouseId: Number(w.warehouseId), minQty: Number(w.minQty || 0), maxQty: Number(w.maxQty || 0) })),
  };
}

export const warehousesApi = {
  list: (q: { keyword?: string; typeId?: string; page?: number }) =>
    api<{ page: Page<Warehouse>; alertCount: number; scopeAll: boolean }>("/api/v1/inventra/warehouses", { query: q }),
  options: () => api<Warehouse[]>("/api/v1/inventra/warehouses/options"),
  all: () => api<Warehouse[]>("/api/v1/inventra/warehouses/all"),
  keepers: () => api<UserRef[]>("/api/v1/inventra/warehouses/keepers"),
  get: (id: number) => api<WarehouseDetail>(`/api/v1/inventra/warehouses/${id}`),
  create: (input: WarehouseInput) =>
    api<Warehouse>("/api/v1/inventra/warehouses", { method: "POST", body: toWarehouseBody(input) }),
  update: (id: number, input: WarehouseInput) =>
    api<Warehouse>(`/api/v1/inventra/warehouses/${id}`, { method: "PUT", body: toWarehouseBody(input) }),
  remove: (id: number) => api<void>(`/api/v1/inventra/warehouses/${id}`, { method: "DELETE" }),
  importExcel: (file: File) => {
    const form = new FormData();
    form.append("file", file);
    return api<ImportResult>("/api/v1/inventra/warehouses/import", { method: "POST", body: form });
  },
  template: () => apiBlob("/api/v1/inventra/warehouses/import-template"),
  types: () => api<WarehouseType[]>("/api/v1/inventra/warehouses/types"),
  addType: (name: string, description: string) =>
    api<WarehouseType>("/api/v1/inventra/warehouses/types", { method: "POST", body: { name, description } }),
  toggleType: (id: number) => api<void>(`/api/v1/inventra/warehouses/types/${id}/toggle`, { method: "POST" }),
};

function toWarehouseBody(input: WarehouseInput) {
  return {
    ...input,
    typeId: nullIfBlank(input.typeId),
    area: nullIfBlank(input.area),
    keeperId: nullIfBlank(input.keeperId),
  };
}

export const lotsApi = {
  list: (q: { keyword?: string; warehouseId?: string; status?: string }) =>
    api<LotList>("/api/v1/inventra/lots", { query: q }),
  get: (id: number) => api<LotDetail>(`/api/v1/inventra/lots/${id}`),
  warehouseProducts: (warehouseId: number) =>
    api<ProductRef[]>(`/api/v1/inventra/lots/warehouse-products/${warehouseId}`),
  create: (input: LotInput) => api<Lot>("/api/v1/inventra/lots", { method: "POST", body: toLotBody(input) }),
  update: (id: number, input: LotInput) =>
    api<Lot>(`/api/v1/inventra/lots/${id}`, { method: "PUT", body: toLotBody(input) }),
  remove: (id: number) => api<void>(`/api/v1/inventra/lots/${id}`, { method: "DELETE" }),
};

function toLotBody(input: LotInput) {
  return {
    ...input,
    receivedDate: nullIfBlank(input.receivedDate),
    items: input.items.map((i) => ({
      id: i.id,
      productId: i.productId ? Number(i.productId) : null,
      declaredQty: nullIfBlank(i.declaredQty),
      mfgDate: nullIfBlank(i.mfgDate),
      expDate: nullIfBlank(i.expDate),
      note: i.note,
    })),
  };
}

export const stockApi = {
  setLimits: (stockId: number, minQty: number, maxQty: number) =>
    api<StockRow>(`/api/v1/inventra/stock/${stockId}/limits`, { method: "PUT", body: { minQty, maxQty } }),
};

export type LabelKind = "product" | "warehouse" | "lot";
export const labelPath = (kind: LabelKind, id: number) => `/api/v1/inventra/labels/${kind}/${id}.png`;

/** Ảnh sản phẩm do backend phục vụ ở /uploads/**. */
export const assetUrl = (path: string | null) => (path ? (path.startsWith("http") ? path : `${API_BASE_URL}${path}`) : null);
