import { useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { stockApi } from "../api/inventra";
import type { StockRow } from "../api/types";

/** Ô sửa nhanh Min/Max trên một dòng tồn. */
export default function StockLimitForm({ row, onError }: { row: StockRow; onError: (message: string | null) => void }) {
  const queryClient = useQueryClient();
  const [min, setMin] = useState(String(row.minQty));
  const [max, setMax] = useState(String(row.maxQty));
  const mutation = useMutation({
    mutationFn: () => stockApi.setLimits(row.id, Number(min || 0), Number(max || 0)),
    onSuccess: () => {
      onError(null);
      queryClient.invalidateQueries();
    },
    onError: (e: Error) => onError(e.message),
  });
  const dirty = String(row.minQty) !== min || String(row.maxQty) !== max;
  return (
    <form
      className="inv-inline-form"
      onSubmit={(e) => {
        e.preventDefault();
        mutation.mutate();
      }}
    >
      <input type="number" min={0} step="0.01" value={min} onChange={(e) => setMin(e.target.value)} aria-label="Tồn tối thiểu" />
      <input type="number" min={0} step="0.01" value={max} onChange={(e) => setMax(e.target.value)} aria-label="Tồn tối đa" />
      <button type="submit" disabled={!dirty || mutation.isPending}>
        {mutation.isPending ? "..." : "Lưu"}
      </button>
    </form>
  );
}
