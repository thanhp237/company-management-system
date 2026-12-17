import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { productsApi, warehousesApi } from "../../api/inventra";
import type { ProductInput, WarehouseLimit } from "../../api/types";
import { ErrorAlert, Loading, PageHeader } from "../../components/ui";

const EMPTY: ProductInput = {
  productCode: "",
  name: "",
  category: "",
  description: "",
  unitPrice: "",
  active: true,
  unit: "",
  productKind: "SAN_XUAT",
  lotManaged: false,
  barcode: "",
  warehouses: [],
};

export default function ProductFormPage() {
  const { id } = useParams();
  const editId = id ? Number(id) : null;
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [form, setForm] = useState<ProductInput>(EMPTY);
  const [image, setImage] = useState<File | null>(null);

  const meta = useQuery({ queryKey: ["products", "meta"], queryFn: productsApi.meta, staleTime: Infinity });
  const warehouses = useQuery({ queryKey: ["warehouses", "all"], queryFn: warehousesApi.all });
  const existing = useQuery({ queryKey: ["products", "detail", editId], queryFn: () => productsApi.get(editId!), enabled: editId !== null });

  useEffect(() => {
    if (!existing.data) return;
    const p = existing.data.product;
    setForm({
      productCode: p.productCode,
      name: p.name,
      category: p.category ?? "",
      description: p.description ?? "",
      unitPrice: p.unitPrice,
      active: p.active,
      unit: p.unit ?? "",
      productKind: p.productKind ?? "SAN_XUAT",
      lotManaged: p.lotManaged,
      barcode: p.barcode,
      warehouses: existing.data.warehouses,
    });
  }, [existing.data]);

  const save = useMutation({
    mutationFn: async () => {
      const saved = editId ? await productsApi.update(editId, form) : await productsApi.create(form);
      if (image) await productsApi.uploadImage(saved.id, image);
      return saved;
    },
    onSuccess: (saved) => {
      queryClient.invalidateQueries();
      navigate(`/products/${saved.id}`);
    },
    onError: () => window.scrollTo({ top: 0, behavior: "smooth" }),
  });

  const set = <K extends keyof ProductInput>(key: K, value: ProductInput[K]) => setForm((f) => ({ ...f, [key]: value }));
  const setRow = (index: number, patch: Partial<WarehouseLimit>) =>
    set("warehouses", form.warehouses.map((row, i) => (i === index ? { ...row, ...patch } : row)));

  if (editId && existing.isLoading) return <Loading />;

  const submit = (e: FormEvent) => {
    e.preventDefault();
    save.mutate();
  };
  const chosen = new Set(form.warehouses.map((w) => String(w.warehouseId)));

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho / Hàng hoá"
        title={editId ? `Sửa ${form.productCode || "hàng hoá"}` : "Thêm hàng hoá"}
        subtitle="Mã, đơn vị tính, mã vạch, kho quản lý và ngưỡng tồn Min/Max."
        actions={
          <Link className="inv-btn" to={editId ? `/products/${editId}` : "/products"}>
            <i className="fas fa-arrow-left" /> Quay lại
          </Link>
        }
      />
      <ErrorAlert error={save.error ?? existing.error} />

      <form className="form-shell" onSubmit={submit}>
        <div className="form-header">
          <span className="icon">
            <i className="fas fa-box" />
          </span>
          <div>
            <h2>Thông tin hàng hoá</h2>
            <p>Dùng khi lập báo giá, hợp đồng và khi nhập/xuất kho.</p>
          </div>
        </div>
        <div className="form-body">
          <div className="form-grid">
            <label>
              <span>Mã hàng hoá</span>
              <input value={form.productCode} onChange={(e) => set("productCode", e.target.value)} placeholder="VD: NVL-PP-01" required />
            </label>
            <label>
              <span>Tên hàng hoá</span>
              <input value={form.name} onChange={(e) => set("name", e.target.value)} required />
            </label>
            <label>
              <span>Danh mục</span>
              <select value={form.category} onChange={(e) => set("category", e.target.value)} required>
                <option value="">Chọn danh mục</option>
                {meta.data?.categories.map((c) => (
                  <option key={c}>{c}</option>
                ))}
              </select>
            </label>
            <label>
              <span>Đơn giá (₫)</span>
              <input type="number" min={0} step="0.01" value={form.unitPrice} onChange={(e) => set("unitPrice", e.target.value)} required />
            </label>
            <label>
              <span>Đơn vị tính</span>
              <input value={form.unit} maxLength={30} onChange={(e) => set("unit", e.target.value)} placeholder="Cái, Bộ, Kg..." required />
            </label>
            <label>
              <span>Loại hàng hoá</span>
              <select value={form.productKind} onChange={(e) => set("productKind", e.target.value)}>
                {meta.data?.kinds.map((k) => (
                  <option key={k.value} value={k.value}>
                    {k.label}
                  </option>
                ))}
              </select>
            </label>
            <label>
              <span>Mã vạch</span>
              <input value={form.barcode} maxLength={80} pattern="[!-~]{1,80}" onChange={(e) => set("barcode", e.target.value)} placeholder="Để trống: SP-[Mã hàng hoá]" />
              <span className="field-hint">Code128 – không dấu, không khoảng trắng.</span>
            </label>
            <label className="toggle-field">
              <input type="checkbox" checked={form.lotManaged} onChange={(e) => set("lotManaged", e.target.checked)} />
              <span>
                <strong>Quản lý theo lô</strong>
                <small>Bắt buộc nhập HSD khi khai báo lô; dùng cho cảnh báo cận hạn.</small>
              </span>
            </label>
            <label className="wide">
              <span>Ảnh (JPG/PNG ≤ 5MB)</span>
              <input type="file" accept="image/png,image/jpeg" onChange={(e) => setImage(e.target.files?.[0] ?? null)} />
            </label>
            <label className="wide">
              <span>Mô tả</span>
              <textarea value={form.description} onChange={(e) => set("description", e.target.value)} rows={3} />
            </label>
            <label className="toggle-field wide">
              <input type="checkbox" checked={form.active} onChange={(e) => set("active", e.target.checked)} />
              <span>
                <strong>Đang kinh doanh</strong>
                <small>Hàng đang kinh doanh xuất hiện khi lập báo giá.</small>
              </span>
            </label>

            <div className="section-title">
              Kho quản lý &amp; ngưỡng tồn
              <small>Không chọn kho nào = hàng hoá không quản kho (dịch vụ, combo...). Min/Max = 0 nghĩa là không cảnh báo.</small>
            </div>
            <div className="wide">
              <div className="table-responsive">
                <table className="rows-table">
                  <thead>
                    <tr>
                      <th style={{ minWidth: 220 }}>Kho</th>
                      <th style={{ width: 140 }}>Tồn tối thiểu</th>
                      <th style={{ width: 140 }}>Tồn tối đa</th>
                      <th style={{ width: 44 }} />
                    </tr>
                  </thead>
                  <tbody>
                    {form.warehouses.map((row, index) => (
                      <tr key={index}>
                        <td>
                          <select value={row.warehouseId ?? ""} onChange={(e) => setRow(index, { warehouseId: e.target.value ? Number(e.target.value) : null })} aria-label="Kho">
                            <option value="">Chọn kho</option>
                            {warehouses.data?.map((w) => (
                              <option key={w.id} value={w.id} disabled={chosen.has(String(w.id)) && String(row.warehouseId) !== String(w.id)}>
                                {w.code} – {w.name}
                              </option>
                            ))}
                          </select>
                        </td>
                        <td>
                          <input type="number" min={0} step="0.01" value={row.minQty} onChange={(e) => setRow(index, { minQty: e.target.value })} aria-label="Tồn tối thiểu" />
                        </td>
                        <td>
                          <input type="number" min={0} step="0.01" value={row.maxQty} onChange={(e) => setRow(index, { maxQty: e.target.value })} aria-label="Tồn tối đa" />
                        </td>
                        <td>
                          <button type="button" className="row-remove" aria-label="Bỏ kho" onClick={() => set("warehouses", form.warehouses.filter((_, i) => i !== index))}>
                            <i className="fas fa-xmark" />
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <button
                type="button"
                className="inv-btn small mt-2"
                disabled={!warehouses.data?.length}
                onClick={() => set("warehouses", [...form.warehouses, { warehouseId: null, minQty: 0, maxQty: 0 }])}
              >
                <i className="fas fa-plus" /> Thêm kho
              </button>
              {warehouses.data?.length === 0 && <div className="field-hint mt-1">Chưa có kho nào. Tạo ở Hàng hoá &amp; kho → Kho.</div>}
            </div>
          </div>
          <div className="form-actions">
            <Link className="inv-btn" to={editId ? `/products/${editId}` : "/products"}>
              Huỷ
            </Link>
            <button className="inv-btn primary" type="submit" disabled={save.isPending}>
              {save.isPending ? <span className="spinner-border spinner-border-sm" /> : <i className="fas fa-floppy-disk" />}
              {editId ? "Lưu thay đổi" : "Tạo hàng hoá"}
            </button>
          </div>
        </div>
      </form>
    </>
  );
}
