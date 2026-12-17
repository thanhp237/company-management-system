import { useEffect, useMemo, useState, type FormEvent } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { lotsApi, warehousesApi } from "../../api/inventra";
import type { LotInput, LotItemInput, ProductRef } from "../../api/types";
import { useAuth } from "../../auth/AuthContext";
import { Alert, Badge, ErrorAlert, Loading, PageHeader, Qty, todayIso } from "../../components/ui";

const emptyRow = (): LotItemInput => ({ id: null, productId: "", declaredQty: "", mfgDate: "", expDate: "", note: "" });

export default function LotFormPage() {
  const { id } = useParams();
  const editId = id ? Number(id) : null;
  const [params] = useSearchParams();
  const { can } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [form, setForm] = useState<LotInput>({
    warehouseId: Number(params.get("warehouseId") ?? 0),
    opening: params.get("opening") === "true" && can("lot.opening"),
    receivedDate: params.get("opening") === "true" ? todayIso() : "",
    note: "",
    items: [emptyRow()],
  });

  const existing = useQuery({ queryKey: ["lots", "detail", editId], queryFn: () => lotsApi.get(editId!), enabled: editId !== null });
  const warehouses = useQuery({ queryKey: ["warehouses", "options"], queryFn: warehousesApi.options, enabled: editId === null });
  const products = useQuery({
    queryKey: ["lots", "warehouse-products", form.warehouseId],
    queryFn: () => lotsApi.warehouseProducts(form.warehouseId),
    enabled: form.warehouseId > 0,
  });

  const lot = existing.data?.lot;
  useEffect(() => {
    if (!lot) return;
    setForm({
      warehouseId: lot.warehouse.id,
      opening: lot.source === "OPENING",
      receivedDate: lot.receivedDate ?? "",
      note: lot.note ?? "",
      items: lot.items.map((i) => ({
        id: i.id,
        productId: i.product.id,
        declaredQty: i.declaredQty,
        mfgDate: i.mfgDate ?? "",
        expDate: i.expDate ?? "",
        note: i.note ?? "",
        locked: i.locked,
      })),
    });
  }, [lot]);

  // Hàng hoá được chọn: hàng của kho + hàng của các dòng sẵn có (có thể đã bị bỏ khỏi kho).
  const productOptions = useMemo(() => {
    const map = new Map<number, ProductRef>();
    products.data?.forEach((p) => map.set(p.id, p));
    lot?.items.forEach((i) => map.has(i.product.id) || map.set(i.product.id, i.product));
    return [...map.values()];
  }, [products.data, lot]);
  const productOf = (pid: LotItemInput["productId"]) => productOptions.find((p) => String(p.id) === String(pid));
  const itemOf = (rowId: number | null) => lot?.items.find((i) => i.id === rowId);

  const save = useMutation({
    mutationFn: () => (editId ? lotsApi.update(editId, form) : lotsApi.create(form)),
    onSuccess: (saved) => {
      queryClient.invalidateQueries();
      navigate(`/inventra/lots/${saved.id}`);
    },
    onError: () => window.scrollTo({ top: 0, behavior: "smooth" }),
  });

  const setRow = (index: number, patch: Partial<LotItemInput>) =>
    setForm((f) => ({ ...f, items: f.items.map((row, i) => (i === index ? { ...row, ...patch } : row)) }));
  const removeRow = (index: number) => setForm((f) => ({ ...f, items: f.items.filter((_, i) => i !== index) }));
  const submit = (e: FormEvent) => {
    e.preventDefault();
    save.mutate();
  };

  if (editId && existing.isLoading) return <Loading />;
  if (editId && !lot) return <ErrorAlert error={existing.error} />;

  const purchase = lot?.source === "PURCHASE";
  const opening = form.opening;
  const backTo = editId ? `/inventra/lots/${editId}` : "/inventra/lots";

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho / Lô hàng"
        title={editId ? `Sửa lô ${lot?.code}` : opening ? "Khai báo tồn đầu kỳ" : "Tạo lô"}
        subtitle={
          opening
            ? "Tồn đầu kỳ được ghi vào kho ngay khi lưu; sửa số lượng sau đó sẽ sinh bút toán điều chỉnh."
            : "Lô tạo tay ở trạng thái Chờ nhập kho cho tới khi có phiếu nhập. Mã lô LOT-[Kho]-[Ngày]-[STT] sinh tự động."
        }
        actions={
          <Link className="inv-btn" to={backTo}>
            <i className="fas fa-arrow-left" /> Quay lại
          </Link>
        }
      />
      <ErrorAlert error={save.error ?? existing.error} />
      {purchase && <Alert tone="warning">Lô sinh từ yêu cầu mua hàng: số lượng do luồng nhập kho quản lý, ở đây chỉ sửa được ghi chú.</Alert>}

      <form className="form-shell" onSubmit={submit}>
        <div className="form-header">
          <span className="icon">
            <i className={`fas ${opening ? "fa-flag-checkered" : "fa-layer-group"}`} />
          </span>
          <div>
            <h2>Thông tin lô</h2>
            <p>Chỉ chọn được hàng hoá đã gán vào kho. Hàng quản lý theo lô bắt buộc có HSD.</p>
          </div>
        </div>
        <div className="form-body">
          <div className="form-grid">
            <label>
              <span>Kho</span>
              {editId ? (
                <input value={`${lot?.warehouse.code} – ${lot?.warehouse.name}`} disabled />
              ) : (
                <select
                  required
                  value={form.warehouseId || ""}
                  onChange={(e) => setForm((f) => ({ ...f, warehouseId: Number(e.target.value), items: [emptyRow()] }))}
                >
                  <option value="">— Chọn kho —</option>
                  {warehouses.data?.map((w) => (
                    <option key={w.id} value={w.id}>
                      {w.code} – {w.name}
                    </option>
                  ))}
                </select>
              )}
            </label>
            <label>
              <span>Ngày nhập {opening && "(*)"}</span>
              <input
                type="date"
                value={form.receivedDate}
                required={opening && !editId}
                disabled={purchase}
                onChange={(e) => setForm((f) => ({ ...f, receivedDate: e.target.value }))}
              />
            </label>
            {!editId && can("lot.opening") && (
              <label className="toggle-field">
                <input type="checkbox" checked={opening} onChange={(e) => setForm((f) => ({ ...f, opening: e.target.checked, receivedDate: f.receivedDate || (e.target.checked ? todayIso() : "") }))} />
                <span>
                  <strong>Tồn đầu kỳ</strong>
                  <small>Ghi tồn ngay khi lưu (Quản lý kho / Quản trị viên).</small>
                </span>
              </label>
            )}
            <label className="wide">
              <span>Ghi chú</span>
              <textarea rows={2} value={form.note} onChange={(e) => setForm((f) => ({ ...f, note: e.target.value }))} />
            </label>
          </div>

          <h3 className="section-title mt-4">Dòng hàng hoá</h3>
          {form.warehouseId > 0 && products.data?.length === 0 && !editId && (
            <Alert tone="warning">
              Kho này chưa được gán hàng hoá nào. Gán kho trong màn <Link to="/products">Hàng hoá</Link> trước khi tạo lô.
            </Alert>
          )}
          <div className="table-responsive">
            <table className="rows-table">
              <thead>
                <tr>
                  <th style={{ minWidth: 240 }}>Hàng hoá (*)</th>
                  <th style={{ minWidth: 110 }}>Số lượng (*)</th>
                  <th>NSX</th>
                  <th>HSD</th>
                  <th style={{ minWidth: 160 }}>Ghi chú</th>
                  {editId && <th>Tồn</th>}
                  <th />
                </tr>
              </thead>
              <tbody>
                {form.items.map((row, index) => {
                  const product = productOf(row.productId);
                  const item = itemOf(row.id);
                  const locked = purchase || !!row.locked;
                  const productLocked = locked || (item ? item.qtyIn > 0 : false);
                  return (
                    <tr key={row.id ?? `new-${index}`} className={locked ? "locked" : undefined}>
                      <td>
                        <select required value={row.productId ?? ""} disabled={productLocked || !form.warehouseId} onChange={(e) => setRow(index, { productId: e.target.value })}>
                          <option value="">— Chọn hàng hoá —</option>
                          {productOptions.map((p) => (
                            <option key={p.id} value={p.id}>
                              {p.productCode} – {p.name}
                            </option>
                          ))}
                        </select>
                        {row.locked && <small className="inv-muted">Dòng đã xuất kho – chỉ sửa ghi chú.</small>}
                      </td>
                      <td>
                        <input type="number" min="0.001" step="any" required value={row.declaredQty} disabled={locked} onChange={(e) => setRow(index, { declaredQty: e.target.value })} />
                        {product?.unit && <small className="inv-muted">{product.unit}</small>}
                      </td>
                      <td>
                        <input type="date" value={row.mfgDate} disabled={locked} onChange={(e) => setRow(index, { mfgDate: e.target.value })} />
                      </td>
                      <td>
                        <input type="date" value={row.expDate} required={!!product?.lotManaged} disabled={locked} onChange={(e) => setRow(index, { expDate: e.target.value })} />
                      </td>
                      <td>
                        <input value={row.note} disabled={purchase} onChange={(e) => setRow(index, { note: e.target.value })} />
                      </td>
                      {editId && (
                        <td style={{ whiteSpace: "nowrap" }}>
                          {item ? (
                            <>
                              <Qty value={item.onHand} /> <Badge value={item.status} />
                            </>
                          ) : (
                            <span className="inv-muted">Mới</span>
                          )}
                        </td>
                      )}
                      <td>
                        {!locked && form.items.length > 1 && (
                          <button type="button" className="inv-icon-btn" title="Xoá dòng" aria-label="Xoá dòng" onClick={() => removeRow(index)}>
                            <i className="fas fa-trash-can" />
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          {!purchase && (
            <button type="button" className="inv-btn mt-2" disabled={!form.warehouseId} onClick={() => setForm((f) => ({ ...f, items: [...f.items, emptyRow()] }))}>
              <i className="fas fa-plus" /> Thêm dòng
            </button>
          )}

          <div className="form-actions">
            <Link className="inv-btn" to={backTo}>
              Huỷ
            </Link>
            <button className="inv-btn primary" type="submit" disabled={save.isPending}>
              <i className="fas fa-floppy-disk" /> {editId ? "Lưu thay đổi" : opening ? "Lưu & ghi tồn" : "Tạo lô"}
            </button>
          </div>
        </div>
      </form>
    </>
  );
}
