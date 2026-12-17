import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { warehousesApi } from "../../api/inventra";
import { useAuth } from "../../auth/AuthContext";
import { Alert, Card, ErrorAlert, Loading, PageHeader } from "../../components/ui";

export default function WarehouseTypesPage() {
  const { can } = useAuth();
  const queryClient = useQueryClient();
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const types = useQuery({ queryKey: ["warehouse-types"], queryFn: warehousesApi.types });
  const add = useMutation({
    mutationFn: () => warehousesApi.addType(name, description),
    onSuccess: () => {
      setName("");
      setDescription("");
      queryClient.invalidateQueries({ queryKey: ["warehouse-types"] });
    },
  });
  const toggle = useMutation({
    mutationFn: (id: number) => warehousesApi.toggleType(id),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["warehouse-types"] }),
  });
  const submit = (e: FormEvent) => {
    e.preventDefault();
    add.mutate();
  };
  const manage = can("warehouse.manage");

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho / Kho"
        title="Loại kho"
        subtitle="Danh mục dùng khi tạo kho và khi import kho từ Excel."
        actions={
          <Link className="inv-btn" to="/inventra/warehouses">
            <i className="fas fa-arrow-left" /> Danh sách kho
          </Link>
        }
      />
      <ErrorAlert error={types.error ?? add.error ?? toggle.error} />
      {add.isSuccess && <Alert tone="success">Đã thêm loại kho.</Alert>}
      <div className="inv-grid-2">
        <section className="table-shell">
          {types.isLoading ? (
            <Loading />
          ) : (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Tên loại kho</th>
                    <th>Mô tả</th>
                    <th>Số kho</th>
                    <th>Trạng thái</th>
                    {manage && <th className="text-end">Thao tác</th>}
                  </tr>
                </thead>
                <tbody>
                  {types.data?.map((t) => (
                    <tr key={t.id}>
                      <td>
                        <strong>{t.name}</strong>
                      </td>
                      <td className="inv-muted">{t.description ?? "—"}</td>
                      <td className="inv-qty">{t.warehouseCount}</td>
                      <td>
                        <span className={`inv-badge ${t.active ? "ok" : "muted"}`}>{t.active ? "Đang dùng" : "Ngừng dùng"}</span>
                      </td>
                      {manage && (
                        <td className="text-end">
                          <button type="button" className="inv-btn small" onClick={() => toggle.mutate(t.id)} disabled={toggle.isPending}>
                            {t.active ? "Ngừng dùng" : "Dùng lại"}
                          </button>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
        {manage && (
          <Card title="Thêm loại kho" icon="fa-plus">
            <form className="form-grid" style={{ gridTemplateColumns: "1fr" }} onSubmit={submit}>
              <label>
                <span>Tên loại kho</span>
                <input value={name} maxLength={100} onChange={(e) => setName(e.target.value)} required />
              </label>
              <label>
                <span>Mô tả</span>
                <textarea value={description} maxLength={500} onChange={(e) => setDescription(e.target.value)} rows={3} />
              </label>
              <button className="inv-btn primary" type="submit" disabled={add.isPending}>
                <i className="fas fa-plus" /> Thêm
              </button>
            </form>
          </Card>
        )}
      </div>
    </>
  );
}
