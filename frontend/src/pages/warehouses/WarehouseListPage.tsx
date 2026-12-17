import { useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { warehousesApi } from "../../api/inventra";
import { ApiError } from "../../api/client";
import type { ImportResult } from "../../api/types";
import { useAuth } from "../../auth/AuthContext";
import { Alert, Empty, ErrorAlert, Loading, PageHeader, Pager, StatCard, downloadBlob, formatQty } from "../../components/ui";

export default function WarehouseListPage() {
  const { can } = useAuth();
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const filters = { keyword: params.get("keyword") ?? "", typeId: params.get("typeId") ?? "", page: Number(params.get("page") ?? 0) };
  const [draft, setDraft] = useState(filters);
  const fileRef = useRef<HTMLInputElement>(null);
  const [importResult, setImportResult] = useState<ImportResult | null>(null);

  const types = useQuery({ queryKey: ["warehouse-types"], queryFn: warehousesApi.types });
  const list = useQuery({ queryKey: ["warehouses", filters], queryFn: () => warehousesApi.list(filters), placeholderData: keepPreviousData });

  const importMutation = useMutation({
    mutationFn: (file: File) => warehousesApi.importExcel(file),
    onSuccess: (result) => {
      setImportResult(result);
      if (fileRef.current) fileRef.current.value = "";
      queryClient.invalidateQueries({ queryKey: ["warehouses"] });
    },
    onError: (error) => {
      if (error instanceof ApiError && error.status === 422 && error.body) setImportResult(error.body as ImportResult);
    },
  });

  const apply = (next: Partial<typeof filters>) => {
    const merged = { ...filters, ...next };
    const search = new URLSearchParams();
    Object.entries(merged).forEach(([k, v]) => v !== "" && v !== 0 && search.set(k, String(v)));
    setParams(search);
  };
  const page = list.data?.page;
  const warehouses = page?.content ?? [];

  return (
    <>
      <PageHeader
        eyebrow="Hàng hoá & kho"
        title="Danh sách kho"
        subtitle={list.data && !list.data.scopeAll ? "Các kho bạn đang phụ trách." : "Kho, thủ kho phụ trách, vị trí và tình trạng tồn."}
        actions={
          <>
            <Link className="inv-btn" to="/inventra/warehouses/types">
              <i className="fas fa-tags" /> Loại kho
            </Link>
            {can("warehouse.manage") && (
              <Link className="inv-btn primary" to="/inventra/warehouses/new">
                <i className="fas fa-plus" /> Thêm kho
              </Link>
            )}
          </>
        }
      />
      <ErrorAlert error={list.error ?? (importMutation.error instanceof ApiError && importMutation.error.status === 422 ? null : importMutation.error)} />
      {importResult && importResult.errors.length === 0 && <Alert tone="success">Đã import {importResult.savedCount} kho.</Alert>}
      {importResult && importResult.errors.length > 0 && (
        <Alert tone="danger">
          Import không thành công – chưa lưu dòng nào. Sửa các lỗi sau rồi import lại:
          <ul className="error-list">
            {importResult.errors.map((e) => (
              <li key={e}>{e}</li>
            ))}
          </ul>
        </Alert>
      )}

      <section className="stat-grid">
        <StatCard tone="success" label="Số kho" value={page?.totalElements ?? "…"} hint="Phù hợp bộ lọc" icon="fa-warehouse" />
        <StatCard tone="danger" label="Cần bổ sung" value={list.data?.alertCount ?? "…"} hint="Cặp hàng–kho hết hàng / dưới Min" icon="fa-triangle-exclamation" />
        <StatCard tone="info" label="Loại kho" value={types.data?.length ?? "…"} hint="Danh mục" icon="fa-tags" to="/inventra/warehouses/types" />
        <StatCard tone="warning" label="Lô hàng" value={<i className="fas fa-arrow-right" />} hint="Xem lô, cận hạn" icon="fa-layer-group" to="/inventra/lots" />
      </section>

      {can("warehouse.manage") && (
        <form
          className="import-bar"
          onSubmit={(e) => {
            e.preventDefault();
            const file = fileRef.current?.files?.[0];
            if (file) {
              setImportResult(null);
              importMutation.mutate(file);
            }
          }}
        >
          <i className="fas fa-file-excel text-success" />
          <strong>Import kho từ Excel</strong>
          <input ref={fileRef} type="file" accept=".xlsx" required aria-label="File Excel" />
          <button type="submit" className="inv-btn primary small" disabled={importMutation.isPending}>
            <i className="fas fa-upload" /> Import
          </button>
          <button type="button" className="inv-btn small" onClick={async () => downloadBlob(await warehousesApi.template(), "mau-import-kho.xlsx")}>
            <i className="fas fa-download" /> File mẫu
          </button>
          <span className="inv-muted">Có lỗi ở bất kỳ dòng nào thì không lưu dòng nào.</span>
        </form>
      )}

      <form
        className="filterbar"
        style={{ ["--cols" as string]: 1 }}
        onSubmit={(e) => {
          e.preventDefault();
          apply({ ...draft, page: 0 });
        }}
      >
        <label>
          <span>Tìm kiếm</span>
          <input value={draft.keyword} onChange={(e) => setDraft({ ...draft, keyword: e.target.value })} placeholder="Mã, tên hoặc địa chỉ kho..." />
        </label>
        <label>
          <span>Loại kho</span>
          <select value={draft.typeId} onChange={(e) => setDraft({ ...draft, typeId: e.target.value })}>
            <option value="">Tất cả loại</option>
            {types.data?.map((t) => (
              <option key={t.id} value={t.id}>
                {t.name}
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
            setDraft({ keyword: "", typeId: "", page: 0 });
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
                  <th>Mã kho</th>
                  <th>Tên kho</th>
                  <th>Loại kho</th>
                  <th>Thủ kho</th>
                  <th>Địa chỉ</th>
                  <th className="text-end">Thao tác</th>
                </tr>
              </thead>
              <tbody>
                {warehouses.map((w) => (
                  <tr key={w.id}>
                    <td>
                      <Link className="code-chip" to={`/inventra/warehouses/${w.id}`}>
                        {w.code}
                      </Link>
                    </td>
                    <td>
                      <strong>{w.name}</strong>
                      {w.area != null && <div className="inv-muted">{formatQty(w.area)} m²</div>}
                    </td>
                    <td>{w.typeName}</td>
                    <td className={w.keeper ? "" : "inv-muted"}>{w.keeper ? w.keeper.fullName || w.keeper.username : "Chưa phân công"}</td>
                    <td className="inv-muted">{w.fullAddress ?? "—"}</td>
                    <td>
                      <div className="row-actions">
                        <Link to={`/inventra/warehouses/${w.id}`} title="Chi tiết" aria-label="Chi tiết">
                          <i className="fas fa-eye" />
                        </Link>
                        {can("warehouse.manage") && (
                          <Link to={`/inventra/warehouses/${w.id}/edit`} title="Sửa" aria-label="Sửa">
                            <i className="fas fa-pen" />
                          </Link>
                        )}
                        {can("label.print") && (
                          <Link to={`/inventra/labels/warehouse/${w.id}`} title="In tem QR" aria-label="In tem QR">
                            <i className="fas fa-qrcode" />
                          </Link>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {warehouses.length === 0 && (
              <Empty icon="fa-warehouse">{list.data?.scopeAll === false ? "Bạn chưa được phân công phụ trách kho nào." : "Chưa có kho phù hợp."}</Empty>
            )}
          </div>
        )}
        {page && <Pager page={page.page} totalPages={page.totalPages} onChange={(p) => apply({ page: p })} />}
      </section>
    </>
  );
}
