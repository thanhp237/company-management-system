import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { lotsApi, warehousesApi } from "../../api/inventra";
import { LOT_ITEM_STATUSES } from "../../api/types";
import { useAuth } from "../../auth/AuthContext";
import { Badge, Empty, ErrorAlert, Loading, PageHeader, Qty, StatCard, formatDate } from "../../components/ui";

export default function LotListPage() {
  const { can } = useAuth();
  const [params, setParams] = useSearchParams();
  const filters = { keyword: params.get("keyword") ?? "", warehouseId: params.get("warehouseId") ?? "", status: params.get("status") ?? "" };
  const [draft, setDraft] = useState(filters);
  const warehouses = useQuery({ queryKey: ["warehouses", "options"], queryFn: warehousesApi.options });
  const list = useQuery({ queryKey: ["lots", filters], queryFn: () => lotsApi.list(filters), placeholderData: keepPreviousData });

  const apply = (next: Partial<typeof filters>) => {
    const merged = { ...filters, ...next };
    const search = new URLSearchParams();
    Object.entries(merged).forEach(([k, v]) => v && search.set(k, v));
    setParams(search);
  };
  const statusLink = (status: string) => `/inventra/lots?status=${status}${filters.warehouseId ? `&warehouseId=${filters.warehouseId}` : ""}`;
  const lots = list.data?.lots ?? [];

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho"
        title="Lô hàng"
        subtitle={`Theo dõi NSX/HSD và tồn từng lô. Cận hạn = còn ≤ ${list.data?.nearExpiryDays ?? 30} ngày.`}
        actions={
          <>
            {can("lot.opening") && (
              <Link className="inv-btn" to="/inventra/lots/new?opening=true">
                <i className="fas fa-flag-checkered" /> Tồn đầu kỳ
              </Link>
            )}
            {can("lot.create") && (
              <Link className="inv-btn primary" to="/inventra/lots/new">
                <i className="fas fa-plus" /> Tạo lô
              </Link>
            )}
          </>
        }
      />
      <ErrorAlert error={list.error} />

      <section className="stat-grid">
        <StatCard tone="success" label="Số lô" value={list.data ? lots.length : "…"} hint="Phù hợp bộ lọc" icon="fa-layer-group" />
        <StatCard tone="warning" label="Dòng cận hạn" value={list.data?.countNear ?? "…"} hint="Ưu tiên xuất trước (FEFO)" icon="fa-hourglass-half" to={statusLink("CAN_HAN")} />
        <StatCard tone="danger" label="Hết hạn còn tồn" value={list.data?.countExpired ?? "…"} hint="Cần xử lý" icon="fa-ban" to={statusLink("DA_HET_HAN")} />
        <StatCard tone="info" label="Dòng chờ nhập" value={list.data?.countWaiting ?? "…"} hint="Chưa nhập kho" icon="fa-truck-ramp-box" to={statusLink("CHO_NHAP")} />
      </section>

      <form
        className="filterbar"
        onSubmit={(e) => {
          e.preventDefault();
          apply(draft);
        }}
      >
        <label>
          <span>Tìm kiếm</span>
          <input value={draft.keyword} onChange={(e) => setDraft({ ...draft, keyword: e.target.value })} placeholder="Mã lô, mã hoặc tên hàng hoá..." />
        </label>
        <label>
          <span>Kho</span>
          <select value={draft.warehouseId} onChange={(e) => setDraft({ ...draft, warehouseId: e.target.value })}>
            <option value="">Tất cả kho</option>
            {warehouses.data?.map((w) => (
              <option key={w.id} value={w.id}>
                {w.code} – {w.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          <span>Trạng thái dòng</span>
          <select value={draft.status} onChange={(e) => setDraft({ ...draft, status: e.target.value })}>
            <option value="">Tất cả</option>
            {LOT_ITEM_STATUSES.map((s) => (
              <option key={s.value} value={s.value}>
                {s.label}
              </option>
            ))}
          </select>
        </label>
        <button className="inv-btn primary" type="submit">
          <i className="fas fa-filter" /> Lọc
        </button>
        <button
          className="inv-btn"
          type="button"
          onClick={() => {
            setDraft({ keyword: "", warehouseId: "", status: "" });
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
                  <th>Mã lô</th>
                  <th>Kho</th>
                  <th>Nguồn</th>
                  <th>Ngày nhập</th>
                  <th style={{ minWidth: 320 }}>Hàng hoá trong lô</th>
                  <th className="text-end">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {lots.map((lot) => (
                  <tr key={lot.id}>
                    <td>
                      <Link className="code-chip" to={`/inventra/lots/${lot.id}`}>
                        {lot.code}
                      </Link>
                    </td>
                    <td>{lot.warehouse.code}</td>
                    <td className="inv-muted">{lot.sourceLabel}</td>
                    <td>{formatDate(lot.receivedDate)}</td>
                    <td>
                      <ul className="lot-items">
                        {lot.items.map((item) => (
                          <li key={item.id}>
                            <strong>{item.product.productCode}</strong> · tồn <Qty value={item.onHand} />/<Qty value={item.declaredQty} />
                            {item.expDate && <span className="inv-muted"> · HSD {formatDate(item.expDate)}</span>} <Badge value={item.status} />
                          </li>
                        ))}
                      </ul>
                    </td>
                    <td>
                      <div className="row-actions">
                        <Link to={`/inventra/lots/${lot.id}`} title="Chi tiết" aria-label="Chi tiết">
                          <i className="fas fa-eye" />
                        </Link>
                        {can("lot.edit") && (
                          <Link to={`/inventra/lots/${lot.id}/edit`} title="Sửa" aria-label="Sửa">
                            <i className="fas fa-pen" />
                          </Link>
                        )}
                        {can("label.print") && (
                          <Link to={`/inventra/labels/lot/${lot.id}`} title="In tem lô" aria-label="In tem lô">
                            <i className="fas fa-qrcode" />
                          </Link>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {lots.length === 0 && <Empty icon="fa-layer-group">Không có lô phù hợp.</Empty>}
          </div>
        )}
      </section>
    </>
  );
}
