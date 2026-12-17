import { Link, useNavigate, useParams } from "react-router-dom";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { labelPath, lotsApi } from "../../api/inventra";
import { useAuth } from "../../auth/AuthContext";
import { AuthImage, Badge, Card, Empty, ErrorAlert, Facts, Loading, PageHeader, Qty, formatDate, formatDateTime, formatQty } from "../../components/ui";

export default function LotDetailPage() {
  const id = Number(useParams().id);
  const { can } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: ["lots", "detail", id], queryFn: () => lotsApi.get(id) });
  const remove = useMutation({
    mutationFn: () => lotsApi.remove(id),
    onSuccess: () => {
      queryClient.invalidateQueries();
      navigate("/inventra/lots");
    },
  });

  if (query.isLoading) return <Loading />;
  if (!query.data) return <ErrorAlert error={query.error} />;
  const { lot, movements, canDelete } = query.data;

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho / Lô hàng"
        title={lot.code}
        subtitle={
          <>
            Kho <Link to={`/inventra/warehouses/${lot.warehouse.id}`}>{lot.warehouse.code} – {lot.warehouse.name}</Link> · {lot.sourceLabel}
          </>
        }
        actions={
          <>
            <Link className="inv-btn" to="/inventra/lots">
              <i className="fas fa-arrow-left" /> Danh sách
            </Link>
            {can("lot.edit") && (
              <Link className="inv-btn primary" to={`/inventra/lots/${id}/edit`}>
                <i className="fas fa-pen" /> Sửa
              </Link>
            )}
          </>
        }
      />
      <ErrorAlert error={remove.error} />

      <div className="inv-grid-2">
        <div>
          <Card title="Dòng hàng" icon="fa-boxes-stacked" flush>
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Hàng hoá</th>
                    <th>Khai báo</th>
                    <th>Đã nhập</th>
                    <th>Đã xuất</th>
                    <th>Tồn</th>
                    <th>NSX / HSD</th>
                    <th>Trạng thái</th>
                  </tr>
                </thead>
                <tbody>
                  {lot.items.map((item) => (
                    <tr key={item.id}>
                      <td>
                        <Link className="code-chip" to={`/products/${item.product.id}`}>
                          {item.product.productCode}
                        </Link>
                        <div className="inv-muted">{item.product.name}</div>
                        {item.note && <div className="inv-muted">{item.note}</div>}
                      </td>
                      <td><Qty value={item.declaredQty} /></td>
                      <td><Qty value={item.qtyIn} /></td>
                      <td><Qty value={item.qtyOut} /></td>
                      <td>
                        <strong><Qty value={item.onHand} /></strong> <span className="inv-muted">{item.product.unit}</span>
                      </td>
                      <td className="inv-muted" style={{ whiteSpace: "nowrap" }}>
                        {formatDate(item.mfgDate)}
                        <br />
                        {formatDate(item.expDate)}
                      </td>
                      <td><Badge value={item.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
          <Card title="Lịch sử biến động" icon="fa-clock-rotate-left" flush>
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Thời gian</th>
                    <th>Hàng hoá</th>
                    <th>Loại</th>
                    <th>Số lượng</th>
                    <th>Ghi chú</th>
                    <th>Người ghi</th>
                  </tr>
                </thead>
                <tbody>
                  {movements.map((m) => (
                    <tr key={m.id}>
                      <td className="inv-muted">{formatDateTime(m.createdAt)}</td>
                      <td>{m.productCode}</td>
                      <td>
                        <span className={`inv-badge ${m.quantity >= 0 ? "ok" : "danger"}`}>{m.typeLabel}</span>
                      </td>
                      <td className="inv-qty">{(m.quantity > 0 ? "+" : "") + formatQty(m.quantity)}</td>
                      <td className="inv-muted">{m.note ?? "—"}</td>
                      <td className="inv-muted">{m.createdBy}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {movements.length === 0 && <Empty icon="fa-receipt">Chưa có biến động – lô chưa nhập kho.</Empty>}
            </div>
          </Card>
        </div>
        <div>
          <Card title="QR lô" icon="fa-qrcode">
            <div className="code-preview qr">
              <AuthImage path={labelPath("lot", id)} alt="QR lô" />
              <span className="code-text">{lot.qrContent}</span>
              {can("label.print") && (
                <Link className="inv-btn primary" to={`/inventra/labels/lot/${id}`}>
                  <i className="fas fa-print" /> In tem
                </Link>
              )}
            </div>
          </Card>
          <Card title="Thông tin lô">
            <Facts
              rows={[
                ["Ngày nhập", lot.receivedDate ? formatDate(lot.receivedDate) : "Chưa nhập"],
                ["Người tạo", lot.createdBy],
                ["Tạo lúc", formatDateTime(lot.createdAt)],
                ["Ghi chú", lot.note],
              ]}
            />
            {can("lot.delete") && (
              <div className="mt-3">
                <button type="button" className="inv-btn danger" disabled={!canDelete || remove.isPending} onClick={() => window.confirm(`Xoá lô ${lot.code}?`) && remove.mutate()}>
                  <i className="fas fa-trash-can" /> Xoá lô
                </button>
                {!canDelete && <div className="inv-muted mt-1">Chỉ xoá được lô chưa nhập kho, hoặc mọi dòng đã hết hạn và không còn tồn.</div>}
              </div>
            )}
          </Card>
        </div>
      </div>
    </>
  );
}
