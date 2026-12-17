import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { assetUrl, productsApi } from "../../api/inventra";
import { useAuth } from "../../auth/AuthContext";
import { Badge, Empty, ErrorAlert, Loading, PageHeader, Pager, Qty, StatCard, formatMoney } from "../../components/ui";

export default function ProductListPage() {
  const { can } = useAuth();
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const filters = {
    keyword: params.get("keyword") ?? "",
    category: params.get("category") ?? "",
    status: params.get("status") ?? "",
    page: Number(params.get("page") ?? 0),
  };
  const [draft, setDraft] = useState(filters);

  const meta = useQuery({ queryKey: ["products", "meta"], queryFn: productsApi.meta, staleTime: Infinity });
  const list = useQuery({ queryKey: ["products", filters], queryFn: () => productsApi.list(filters), placeholderData: keepPreviousData });
  const deactivate = useMutation({
    mutationFn: (id: number) => productsApi.setActive(id, false),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ["products"] }),
  });

  const apply = (next: Partial<typeof filters>) => {
    const merged = { ...filters, ...next };
    const search = new URLSearchParams();
    Object.entries(merged).forEach(([k, v]) => v !== "" && v !== 0 && search.set(k, String(v)));
    setParams(search);
  };

  const products = list.data?.content ?? [];
  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho"
        title="Danh mục hàng hoá"
        subtitle="Hàng hoá, giá bán, tồn kho theo từng kho và trạng thái kinh doanh."
        actions={
          can("product.create") && (
            <Link className="inv-btn primary" to="/products/new">
              <i className="fas fa-plus" /> Thêm hàng hoá
            </Link>
          )
        }
      />
      <ErrorAlert error={list.error ?? deactivate.error} />

      <section className="stat-grid">
        <StatCard tone="success" label="Hàng hoá" value={list.data?.totalElements ?? "…"} hint="Phù hợp bộ lọc" icon="fa-boxes-stacked" />
        <StatCard tone="info" label="Đang kinh doanh" value={products.filter((p) => p.active).length} hint="Trong trang này" icon="fa-circle-check" />
        <StatCard
          tone="danger"
          label="Cần bổ sung"
          value={products.filter((p) => ["HET_HANG", "DUOI_MIN"].includes(p.stock?.worstStatus?.value ?? "")).length}
          hint="Hết hàng / dưới Min (trang này)"
          icon="fa-triangle-exclamation"
        />
        <StatCard tone="warning" label="Không quản kho" value={products.filter((p) => !p.stock?.warehouseCount).length} hint="Trong trang này" icon="fa-box-open" />
      </section>

      <form
        className="filterbar"
        onSubmit={(e) => {
          e.preventDefault();
          apply({ ...draft, page: 0 });
        }}
      >
        <label>
          <span>Tìm kiếm</span>
          <input value={draft.keyword} onChange={(e) => setDraft({ ...draft, keyword: e.target.value })} placeholder="Mã, tên, mã vạch, danh mục..." />
        </label>
        <label>
          <span>Danh mục</span>
          <select value={draft.category} onChange={(e) => setDraft({ ...draft, category: e.target.value })}>
            <option value="">Tất cả danh mục</option>
            {meta.data?.categories.map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
        </label>
        <label>
          <span>Kinh doanh</span>
          <select value={draft.status} onChange={(e) => setDraft({ ...draft, status: e.target.value })}>
            <option value="">Tất cả</option>
            <option value="ACTIVE">Đang kinh doanh</option>
            <option value="INACTIVE">Ngừng kinh doanh</option>
          </select>
        </label>
        <button className="inv-btn primary" type="submit" aria-label="Lọc">
          <i className="fas fa-filter" /> Lọc
        </button>
        <button
          className="inv-btn"
          type="button"
          onClick={() => {
            setDraft({ keyword: "", category: "", status: "", page: 0 });
            setParams({});
          }}
        >
          <i className="fas fa-xmark" /> Xoá lọc
        </button>
      </form>

      <section className="table-shell">
        {list.isLoading ? (
          <Loading />
        ) : (
          <div className="table-responsive">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Mã</th>
                  <th>Hàng hoá</th>
                  <th>ĐVT</th>
                  <th>Đơn giá</th>
                  <th>Tồn kho</th>
                  <th>Kinh doanh</th>
                  <th className="text-end">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {products.map((p) => (
                  <tr key={p.id}>
                    <td>
                      <Link className="code-chip" to={`/products/${p.id}`}>
                        {p.productCode}
                      </Link>
                    </td>
                    <td>
                      <div className="product-identity">
                        {p.imageUrl ? (
                          <img className="product-thumb" src={assetUrl(p.imageUrl)!} alt="" />
                        ) : (
                          <span className="product-thumb">
                            <i className="fas fa-box" />
                          </span>
                        )}
                        <div>
                          <Link className="text-reset text-decoration-none fw-bold" to={`/products/${p.id}`}>
                            {p.name}
                          </Link>
                          <div className="inv-muted">
                            {[p.category, p.productKindLabel, p.lotManaged ? "Quản lý lô" : null].filter(Boolean).join(" · ")}
                          </div>
                        </div>
                      </div>
                    </td>
                    <td>{p.unit ?? "—"}</td>
                    <td className="inv-qty">{formatMoney(p.unitPrice)}</td>
                    <td>
                      {p.stock && p.stock.warehouseCount > 0 ? (
                        <>
                          <Qty value={p.stock.totalOnHand} /> <span className="inv-muted">/ {p.stock.warehouseCount} kho</span>
                          <div>
                            <Badge value={p.stock.worstStatus} />
                          </div>
                        </>
                      ) : (
                        <span className="inv-muted">Không quản kho</span>
                      )}
                    </td>
                    <td>
                      <span className={`status-pill ${p.active ? "active" : "inactive"}`}>{p.active ? "Đang KD" : "Ngừng KD"}</span>
                    </td>
                    <td>
                      <div className="row-actions">
                        <Link to={`/products/${p.id}`} title="Chi tiết" aria-label="Chi tiết">
                          <i className="fas fa-eye" />
                        </Link>
                        {can("product.edit") && (
                          <Link to={`/products/${p.id}/edit`} title="Sửa" aria-label="Sửa">
                            <i className="fas fa-pen" />
                          </Link>
                        )}
                        {can("product.edit") && p.active && (
                          <button
                            type="button"
                            className="danger"
                            title="Ngừng kinh doanh"
                            aria-label="Ngừng kinh doanh"
                            onClick={() => window.confirm(`Ngừng kinh doanh ${p.productCode}?`) && deactivate.mutate(p.id)}
                          >
                            <i className="fas fa-ban" />
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {products.length === 0 && <Empty icon="fa-box-open">Không có hàng hoá phù hợp.</Empty>}
          </div>
        )}
        {list.data && <Pager page={list.data.page} totalPages={list.data.totalPages} onChange={(page) => apply({ page })} />}
      </section>
    </>
  );
}
