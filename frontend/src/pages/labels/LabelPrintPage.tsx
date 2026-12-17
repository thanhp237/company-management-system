import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import { labelPath, lotsApi, productsApi, warehousesApi } from "../../api/inventra";
import { AuthImage, ErrorAlert, Loading, PageHeader } from "../../components/ui";

type Kind = "product" | "warehouse" | "lot";
interface LabelInfo {
  title: string;
  subtitle: string;
  back: string;
}

async function loadInfo(kind: Kind, id: number): Promise<LabelInfo> {
  if (kind === "product") {
    const { product } = await productsApi.get(id);
    return { title: product.name, subtitle: `${product.productCode}${product.unit ? ` · ${product.unit}` : ""}`, back: `/products/${id}` };
  }
  if (kind === "warehouse") {
    const { warehouse } = await warehousesApi.get(id);
    return { title: warehouse.name, subtitle: warehouse.locationCode, back: `/inventra/warehouses/${id}` };
  }
  const { lot } = await lotsApi.get(id);
  return { title: lot.code, subtitle: `Kho ${lot.warehouse.code} · ${lot.items.length} dòng hàng`, back: `/inventra/lots/${id}` };
}

const KIND_LABEL: Record<Kind, string> = { product: "Mã vạch hàng hoá", warehouse: "QR vị trí kho", lot: "QR lô hàng" };

export default function LabelPrintPage() {
  const params = useParams();
  const kind = params.kind as Kind;
  const id = Number(params.id);
  const [copies, setCopies] = useState(6);
  const valid = kind in KIND_LABEL && id > 0;
  const info = useQuery({ queryKey: ["label", kind, id], queryFn: () => loadInfo(kind, id), enabled: valid });

  if (!valid) return <ErrorAlert error={new Error("Loại tem không hợp lệ")} />;
  if (info.isLoading) return <Loading />;
  if (!info.data) return <ErrorAlert error={info.error} />;
  const count = Math.min(60, Math.max(1, copies || 1));

  return (
    <>
      <div className="no-print">
        <PageHeader
          eyebrow="Hàng hoá & kho / In tem"
          title={KIND_LABEL[kind]}
          subtitle={`${info.data.title} – ${info.data.subtitle}`}
          actions={
            <>
              <Link className="inv-btn" to={info.data.back}>
                <i className="fas fa-arrow-left" /> Quay lại
              </Link>
              <label className="inline-field">
                <span>Số tem</span>
                <input type="number" min={1} max={60} value={copies} onChange={(e) => setCopies(Number(e.target.value))} />
              </label>
              <button type="button" className="inv-btn primary" onClick={() => window.print()}>
                <i className="fas fa-print" /> In
              </button>
            </>
          }
        />
      </div>
      <section className="label-sheet">
        {Array.from({ length: count }, (_, i) => (
          <div key={i} className={`label${kind === "product" ? "" : " qr"}`}>
            <strong>{info.data.title}</strong>
            <AuthImage path={labelPath(kind, id)} alt={info.data.subtitle} />
            <span>{info.data.subtitle}</span>
          </div>
        ))}
      </section>
    </>
  );
}
