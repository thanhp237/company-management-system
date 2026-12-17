import { useEffect, useState, type ReactNode } from "react";
import { Link } from "react-router-dom";
import { apiBlob } from "../api/client";
import type { EnumValue } from "../api/types";

export function PageHeader(props: { eyebrow: string; title: ReactNode; subtitle?: ReactNode; actions?: ReactNode }) {
  return (
    <div className="management-taskbar">
      <div>
        <p className="management-eyebrow">{props.eyebrow}</p>
        <h1>{props.title}</h1>
        {props.subtitle && <p className="management-subtitle">{props.subtitle}</p>}
      </div>
      {props.actions && <div className="management-actions">{props.actions}</div>}
    </div>
  );
}

export function StatCard(props: { tone: "success" | "info" | "danger" | "warning"; label: string; value: ReactNode; hint: string; icon: string; to?: string }) {
  const body = (
    <>
      <span>{props.label}</span>
      <strong>{props.value}</strong>
      <small>
        <i className={`fas ${props.icon}`} /> {props.hint}
      </small>
    </>
  );
  return props.to ? (
    <Link className={`stat-card ${props.tone} link`} to={props.to}>
      {body}
    </Link>
  ) : (
    <article className={`stat-card ${props.tone}`}>{body}</article>
  );
}

export function Badge({ value, fallback = "—" }: { value: EnumValue | null | undefined; fallback?: string }) {
  if (!value) return <span className="inv-badge muted">{fallback}</span>;
  return <span className={`inv-badge ${value.tone}`}>{value.label}</span>;
}

const qtyFormat = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });
export const formatQty = (value: number | null | undefined) => qtyFormat.format(Number(value ?? 0));
export const formatMoney = (value: number | null | undefined) =>
  new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 0 }).format(Number(value ?? 0)) + " ₫";
export const formatDate = (iso: string | null | undefined) => {
  if (!iso) return "—";
  const [y, m, d] = iso.slice(0, 10).split("-");
  return `${d}/${m}/${y}`;
};
export const formatDateTime = (iso: string | null | undefined) =>
  iso ? `${formatDate(iso)} ${iso.slice(11, 16)}` : "—";
export const todayIso = () => {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
};

export function Qty({ value }: { value: number | null | undefined }) {
  return <span className="inv-qty">{formatQty(value)}</span>;
}

export function Alert({ tone, children }: { tone: "success" | "danger" | "warning"; children: ReactNode }) {
  const icon = tone === "success" ? "fa-circle-check" : tone === "danger" ? "fa-circle-exclamation" : "fa-triangle-exclamation";
  return (
    <div className={`management-alert ${tone}`} role={tone === "danger" ? "alert" : "status"}>
      <i className={`fas ${icon}`} />
      <div>{children}</div>
    </div>
  );
}

export function ErrorAlert({ error }: { error: unknown }) {
  if (!error) return null;
  return <Alert tone="danger">{error instanceof Error ? error.message : "Có lỗi xảy ra"}</Alert>;
}

export function Loading({ label = "Đang tải..." }: { label?: string }) {
  return (
    <div className="inv-loading">
      <span className="spinner-border spinner-border-sm" /> {label}
    </div>
  );
}

export function Empty({ icon, children }: { icon: string; children: ReactNode }) {
  return (
    <div className="inv-empty">
      <i className={`fas ${icon}`} />
      <span>{children}</span>
    </div>
  );
}

export function Card(props: { title: ReactNode; icon?: string; actions?: ReactNode; children: ReactNode; flush?: boolean }) {
  return (
    <section className="inv-card">
      <div className="inv-card-header">
        <h2>
          {props.icon && <i className={`fas ${props.icon} me-2`} />}
          {props.title}
        </h2>
        {props.actions}
      </div>
      {props.flush ? props.children : <div className="inv-card-body">{props.children}</div>}
    </section>
  );
}

export function Pager(props: { page: number; totalPages: number; onChange: (page: number) => void; label?: string }) {
  if (props.totalPages <= 1) return null;
  return (
    <div className="inv-pagination">
      <span>{props.label ?? `Trang ${props.page + 1} / ${props.totalPages}`}</span>
      <div>
        <button type="button" disabled={props.page <= 0} onClick={() => props.onChange(props.page - 1)} aria-label="Trang trước">
          <i className="fas fa-chevron-left" />
        </button>
        <span className="current">{props.page + 1}</span>
        <button type="button" disabled={props.page >= props.totalPages - 1} onClick={() => props.onChange(props.page + 1)} aria-label="Trang sau">
          <i className="fas fa-chevron-right" />
        </button>
      </div>
    </div>
  );
}

/** Ảnh lấy qua API có token (thẻ img không gửi được header Authorization). */
export function AuthImage({ path, alt, className, width }: { path: string; alt: string; className?: string; width?: number }) {
  const [src, setSrc] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    let url: string | null = null;
    let cancelled = false;
    setFailed(false);
    apiBlob(path)
      .then((blob) => {
        if (cancelled) return;
        url = URL.createObjectURL(blob);
        setSrc(url);
      })
      .catch(() => !cancelled && setFailed(true));
    return () => {
      cancelled = true;
      if (url) URL.revokeObjectURL(url);
    };
  }, [path]);
  if (failed) return <span className="inv-muted">Không tải được ảnh</span>;
  if (!src) return <span className="spinner-border spinner-border-sm" aria-label="Đang tải ảnh" />;
  return <img src={src} alt={alt} className={className} width={width} />;
}

export function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function Facts({ rows }: { rows: [string, ReactNode][] }) {
  return (
    <dl className="inv-facts">
      {rows.map(([k, v]) => (
        <div key={k} className="inv-fact">
          <dt>{k}</dt>
          <dd>{v ?? "—"}</dd>
        </div>
      ))}
    </dl>
  );
}
