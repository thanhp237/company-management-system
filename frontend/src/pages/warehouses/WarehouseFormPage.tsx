import { useEffect, useState, type FormEvent } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { warehousesApi } from "../../api/inventra";
import type { WarehouseInput } from "../../api/types";
import { ErrorAlert, Loading, PageHeader } from "../../components/ui";

const EMPTY: WarehouseInput = { code: "", name: "", typeId: "", area: "", keeperId: "", province: "", ward: "", address: "", note: "" };

export default function WarehouseFormPage() {
  const { id } = useParams();
  const editId = id ? Number(id) : null;
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [form, setForm] = useState<WarehouseInput>(EMPTY);

  const types = useQuery({ queryKey: ["warehouse-types"], queryFn: warehousesApi.types });
  const keepers = useQuery({ queryKey: ["warehouse-keepers"], queryFn: warehousesApi.keepers });
  const existing = useQuery({ queryKey: ["warehouses", "detail", editId], queryFn: () => warehousesApi.get(editId!), enabled: editId !== null });

  useEffect(() => {
    const w = existing.data?.warehouse;
    if (!w) return;
    setForm({
      code: w.code,
      name: w.name,
      typeId: w.typeId,
      area: w.area ?? "",
      keeperId: w.keeper?.id ?? "",
      province: w.province ?? "",
      ward: w.ward ?? "",
      address: w.address ?? "",
      note: w.note ?? "",
    });
  }, [existing.data]);

  const save = useMutation({
    mutationFn: () => (editId ? warehousesApi.update(editId, form) : warehousesApi.create(form)),
    onSuccess: (saved) => {
      queryClient.invalidateQueries();
      navigate(`/inventra/warehouses/${saved.id}`);
    },
    onError: () => window.scrollTo({ top: 0, behavior: "smooth" }),
  });
  const set = (key: keyof WarehouseInput, value: string) => setForm((f) => ({ ...f, [key]: value }));
  const submit = (e: FormEvent) => {
    e.preventDefault();
    save.mutate();
  };

  if (editId && existing.isLoading) return <Loading />;
  const typeOptions = types.data?.filter((t) => t.active || String(t.id) === String(form.typeId)) ?? [];

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho / Kho"
        title={editId ? `Sửa kho ${form.code}` : "Thêm kho"}
        subtitle="Mã vị trí LOC-[Mã kho] và nội dung QR được sinh tự động từ mã kho."
        actions={
          <Link className="inv-btn" to={editId ? `/inventra/warehouses/${editId}` : "/inventra/warehouses"}>
            <i className="fas fa-arrow-left" /> Quay lại
          </Link>
        }
      />
      <ErrorAlert error={save.error ?? existing.error} />
      <form className="form-shell" onSubmit={submit}>
        <div className="form-header">
          <span className="icon">
            <i className="fas fa-warehouse" />
          </span>
          <div>
            <h2>Thông tin kho</h2>
            <p>Thủ kho được chọn chỉ thấy dữ liệu của các kho mình phụ trách.</p>
          </div>
        </div>
        <div className="form-body">
          <div className="form-grid">
            <label>
              <span>Mã kho</span>
              <input
                value={form.code}
                onChange={(e) => set("code", e.target.value.toUpperCase())}
                pattern="[A-Za-z0-9_\-]{2,30}"
                maxLength={30}
                readOnly={editId !== null}
                placeholder="VD: KHO-HN01"
                required
              />
              <span className="field-hint">{editId ? "Không đổi được mã kho vì đã in trên tem." : "Chữ, số, - và _. Không đổi được sau khi tạo."}</span>
            </label>
            <label>
              <span>Tên kho</span>
              <input value={form.name} maxLength={150} onChange={(e) => set("name", e.target.value)} required />
            </label>
            <label>
              <span>Loại kho</span>
              <select value={form.typeId} onChange={(e) => set("typeId", e.target.value)} required>
                <option value="">Chọn loại kho</option>
                {typeOptions.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.name}
                  </option>
                ))}
              </select>
            </label>
            <label>
              <span>Thủ kho phụ trách</span>
              <select value={form.keeperId} onChange={(e) => set("keeperId", e.target.value)}>
                <option value="">Chưa phân công</option>
                {keepers.data?.map((u) => (
                  <option key={u.id} value={u.id}>
                    {(u.fullName || u.username) + ` (${u.username})`}
                  </option>
                ))}
              </select>
              {keepers.data?.length === 0 && <span className="field-hint">Chưa có nhân viên nào mang vai trò Thủ kho.</span>}
            </label>
            <label>
              <span>Diện tích (m²)</span>
              <input type="number" min={0} step="0.01" value={form.area} onChange={(e) => set("area", e.target.value)} />
            </label>
            <label>
              <span>Tỉnh / Thành phố</span>
              <input value={form.province} maxLength={100} onChange={(e) => set("province", e.target.value)} />
            </label>
            <label>
              <span>Phường / Xã</span>
              <input value={form.ward} maxLength={100} onChange={(e) => set("ward", e.target.value)} />
            </label>
            <label>
              <span>Địa chỉ</span>
              <input value={form.address} maxLength={255} onChange={(e) => set("address", e.target.value)} placeholder="Số nhà, đường" />
            </label>
            <label className="wide">
              <span>Ghi chú</span>
              <textarea value={form.note} onChange={(e) => set("note", e.target.value)} rows={3} />
            </label>
          </div>
          <div className="form-actions">
            <Link className="inv-btn" to="/inventra/warehouses">
              Huỷ
            </Link>
            <button className="inv-btn primary" type="submit" disabled={save.isPending}>
              <i className="fas fa-floppy-disk" /> {editId ? "Lưu thay đổi" : "Tạo kho"}
            </button>
          </div>
        </div>
      </form>
    </>
  );
}
