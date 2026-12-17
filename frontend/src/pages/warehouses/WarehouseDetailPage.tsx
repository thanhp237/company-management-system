import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { labelPath, warehousesApi } from "../../api/inventra";
import { useAuth } from "../../auth/AuthContext";
import StockLimitForm from "../../components/StockLimitForm";
import { AuthImage, Badge, Card, Empty, ErrorAlert, Facts, Loading, PageHeader, Qty, StatCard, formatQty } from "../../components/ui";

export default function WarehouseDetailPage() {
  const id = Number(useParams().id);
  const { can } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [limitError, setLimitError] = useState<string | null>(null);
  const query = useQuery({ queryKey: ["warehouses", "detail", id], queryFn: () => warehousesApi.get(id) });
  const remove = useMutation({
    mutationFn: () => warehousesApi.remove(id),
    onSuccess: () => {
      queryClient.invalidateQueries();
      navigate("/inventra/warehouses");
    },
  });

  if (query.isLoading) return <Loading />;
  if (!query.data) return <ErrorAlert error={query.error} />;
  const { warehouse: w, stock, totalOnHand, alertRows, canDelete } = query.data;
  const canLimit = can("stock.limit");

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho / Kho"
        title={w.name}
        subtitle={
          <>
            <span className="code-chip">{w.code}</span> · {w.typeName}
          </>
        }
        actions={
          <>
            <Link className="inv-btn" to="/inventra/warehouses">
              <i className="fas fa-arrow-left" /> Danh sách
            </Link>
            <Link className="inv-btn" to={`/inventra/lots?warehouseId=${id}`}>
              <i className="fas fa-layer-group" /> Lô trong kho
            </Link>
            {can("warehouse.manage") && (
              <Link className="inv-btn primary" to={`/inventra/warehouses/${id}/edit`}>
                <i className="fas fa-pen" /> Sửa
              </Link>
            )}
          </>
        }
      />
      <ErrorAlert error={remove.error ?? (limitError ? new Error(limitError) : null)} />

      <section className="stat-grid">
        <StatCard tone="success" label="Mặt hàng quản lý" value={stock.length} hint="Cặp hàng hoá – kho" icon="fa-boxes-stacked" />
        <StatCard tone="info" label="Tổng tồn" value={formatQty(totalOnHand)} hint="Cộng mọi đơn vị tính" icon="fa-scale-balanced" />
        <StatCard tone="danger" label="Cần bổ sung" value={alertRows} hint="Hết hàng / dưới Min" icon="fa-triangle-exclamation" />
        <StatCard tone="warning" label="Thủ kho" value={<span style={{ fontSize: 18 }}>{w.keeper ? w.keeper.fullName || w.keeper.username : "Chưa có"}</span>} hint="Phụ trách" icon="fa-user-shield" />
      </section>

      <div className="inv-grid-2">
        <Card
          title="Tồn theo hàng hoá"
          icon="fa-boxes-stacked"
          flush
          actions={
            can("lot.create") && (
              <Link className="inv-btn small" to={`/inventra/lots/new?warehouseId=${id}`}>
                <i className="fas fa-plus" /> Tạo lô
              </Link>
            )
          }
        >
          <div className="table-responsive">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Hàng hoá</th>
                  <th>Tồn</th>
                  <th>Min / Max</th>
                  <th>Trạng thái</th>
                  {canLimit && <th className="text-end">Đặt ngưỡng</th>}
                </tr>
              </thead>
              <tbody>
                {stock.map((row) => (
                  <tr key={row.id}>
                    <td>
                      <Link className="code-chip" to={`/products/${row.product!.id}`}>
                        {row.product!.productCode}
                      </Link>
                      <div className="inv-muted">{row.product!.name}</div>
                    </td>
                    <td>
                      <Qty value={row.onHand} /> <span className="inv-muted">{row.product!.unit}</span>
                    </td>
                    <td className="inv-qty">
                      <Qty value={row.minQty} /> / <Qty value={row.maxQty} />
                    </td>
                    <td>
                      <Badge value={row.status} />
                    </td>
                    {canLimit && (
                      <td className="text-end">
                        <StockLimitForm key={`${row.id}-${row.minQty}-${row.maxQty}`} row={row} onError={setLimitError} />
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
            {stock.length === 0 && <Empty icon="fa-box-open">Chưa có hàng hoá nào được gán vào kho này. Gán kho ở form hàng hoá.</Empty>}
          </div>
        </Card>

        <div>
          <Card title="QR vị trí" icon="fa-qrcode">
            <div className="code-preview qr">
              <AuthImage path={labelPath("warehouse", id)} alt="QR kho" />
              <span className="code-text">{w.qrContent}</span>
              {can("label.print") && (
                <Link className="inv-btn primary" to={`/inventra/labels/warehouse/${id}`}>
                  <i className="fas fa-print" /> In tem
                </Link>
              )}
            </div>
          </Card>
          <Card title="Thông tin kho">
            <Facts
              rows={[
                ["Mã vị trí", <span className="code-text">{w.locationCode}</span>],
                ["Diện tích", w.area != null ? `${formatQty(w.area)} m²` : null],
                ["Địa chỉ", w.fullAddress],
                ["Ghi chú", w.note],
              ]}
            />
            {can("warehouse.manage") && (
              <div className="mt-3">
                <button
                  type="button"
                  className="inv-btn danger"
                  disabled={!canDelete || remove.isPending}
                  onClick={() => window.confirm(`Xoá kho ${w.code}?`) && remove.mutate()}
                >
                  <i className="fas fa-trash-can" /> Xoá kho
                </button>
                {!canDelete && <div className="inv-muted mt-1">Kho còn tồn hoặc còn lô nên chưa xoá được.</div>}
              </div>
            )}
          </Card>
        </div>
      </div>
    </>
  );
}
