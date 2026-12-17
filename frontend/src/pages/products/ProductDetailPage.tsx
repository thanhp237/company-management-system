import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { assetUrl, labelPath, productsApi } from "../../api/inventra";
import { useAuth } from "../../auth/AuthContext";
import StockLimitForm from "../../components/StockLimitForm";
import { AuthImage, Badge, Card, Empty, ErrorAlert, Facts, Loading, PageHeader, Qty, formatMoney } from "../../components/ui";

export default function ProductDetailPage() {
  const id = Number(useParams().id);
  const { can } = useAuth();
  const [limitError, setLimitError] = useState<string | null>(null);
  const query = useQuery({ queryKey: ["products", "detail", id], queryFn: () => productsApi.get(id) });

  if (query.isLoading) return <Loading />;
  if (!query.data) return <ErrorAlert error={query.error} />;
  const { product, stock, totalOnHand } = query.data;
  const canLimit = can("stock.limit");

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho / Hàng hoá"
        title={product.name}
        subtitle={
          <>
            <span className="code-chip">{product.productCode}</span> {product.productKindLabel && `· ${product.productKindLabel}`}
            {product.lotManaged && " · Quản lý theo lô"}
          </>
        }
        actions={
          <>
            <Link className="inv-btn" to="/products">
              <i className="fas fa-arrow-left" /> Danh sách
            </Link>
            {can("product.edit") && (
              <Link className="inv-btn primary" to={`/products/${id}/edit`}>
                <i className="fas fa-pen" /> Sửa
              </Link>
            )}
          </>
        }
      />
      {limitError && <ErrorAlert error={new Error(limitError)} />}

      <div className="inv-grid-2">
        <div>
          <Card
            title="Tồn theo kho"
            icon="fa-warehouse"
            flush
            actions={
              <span className="inv-muted">
                Tổng <Qty value={totalOnHand} /> {product.unit}
              </span>
            }
          >
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Kho</th>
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
                        <Link className="code-chip" to={`/inventra/warehouses/${row.warehouse.id}`}>
                          {row.warehouse.code}
                        </Link>
                        <div className="inv-muted">{row.warehouse.name}</div>
                      </td>
                      <td>
                        <Qty value={row.onHand} />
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
              {stock.length === 0 && <Empty icon="fa-box-open">Hàng hoá chưa gán kho nào (hoặc không thuộc kho bạn phụ trách).</Empty>}
            </div>
          </Card>
          <Card title="Thông tin hàng hoá">
            <Facts
              rows={[
                ["Danh mục", product.category],
                ["Đơn vị tính", product.unit ?? "Chưa nhập"],
                ["Đơn giá", formatMoney(product.unitPrice)],
                ["Kinh doanh", <span className={`status-pill ${product.active ? "active" : "inactive"}`}>{product.active ? "Đang kinh doanh" : "Ngừng kinh doanh"}</span>],
                ["Mô tả", product.description],
              ]}
            />
          </Card>
        </div>
        <div>
          <Card title="Mã vạch" icon="fa-barcode">
            <div className="code-preview">
              <AuthImage path={labelPath("product", id)} alt={`Mã vạch ${product.barcode}`} width={320} />
              <span className="code-text">{product.barcode}</span>
              {can("label.print") && (
                <Link className="inv-btn primary" to={`/inventra/labels/product/${id}`}>
                  <i className="fas fa-print" /> In tem
                </Link>
              )}
            </div>
          </Card>
          {product.imageUrl && (
            <Card title="Ảnh">
              <img src={assetUrl(product.imageUrl)!} alt={product.name} style={{ width: "100%", borderRadius: 6 }} />
            </Card>
          )}
        </div>
      </div>
    </>
  );
}
