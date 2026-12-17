import type { ReactNode } from "react";
import { Navigate, Route, Routes, useLocation } from "react-router-dom";
import { useAuth } from "./auth/AuthContext";
import AppLayout from "./layout/AppLayout";
import { homePathFor } from "./layout/menu";
import LoginPage from "./pages/LoginPage";
import NotFoundPage from "./pages/NotFoundPage";
import ProductListPage from "./pages/products/ProductListPage";
import ProductDetailPage from "./pages/products/ProductDetailPage";
import ProductFormPage from "./pages/products/ProductFormPage";
import WarehouseListPage from "./pages/warehouses/WarehouseListPage";
import WarehouseDetailPage from "./pages/warehouses/WarehouseDetailPage";
import WarehouseFormPage from "./pages/warehouses/WarehouseFormPage";
import WarehouseTypesPage from "./pages/warehouses/WarehouseTypesPage";
import LotListPage from "./pages/lots/LotListPage";
import LotDetailPage from "./pages/lots/LotDetailPage";
import LotFormPage from "./pages/lots/LotFormPage";
import LabelPrintPage from "./pages/labels/LabelPrintPage";
import { Loading } from "./components/ui";

function RequireAuth({ children }: { children: ReactNode }) {
  const { me, loading } = useAuth();
  const location = useLocation();
  if (loading) return <Loading label="Đang kiểm tra đăng nhập..." />;
  if (!me) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  return <>{children}</>;
}

function RequirePermission({ permission, children }: { permission: string; children: ReactNode }) {
  const { can } = useAuth();
  if (!can(permission)) return <NotFoundPage forbidden />;
  return <>{children}</>;
}

export default function App() {
  const { me } = useAuth();
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route
        element={
          <RequireAuth>
            <AppLayout />
          </RequireAuth>
        }
      >
        <Route index element={<Navigate to={homePathFor(me?.role)} replace />} />
        <Route path="products" element={<RequirePermission permission="inventra.view"><ProductListPage /></RequirePermission>} />
        <Route path="products/new" element={<RequirePermission permission="product.create"><ProductFormPage /></RequirePermission>} />
        <Route path="products/:id" element={<RequirePermission permission="inventra.view"><ProductDetailPage /></RequirePermission>} />
        <Route path="products/:id/edit" element={<RequirePermission permission="product.edit"><ProductFormPage /></RequirePermission>} />
        <Route path="inventra/warehouses" element={<RequirePermission permission="inventra.view"><WarehouseListPage /></RequirePermission>} />
        <Route path="inventra/warehouses/new" element={<RequirePermission permission="warehouse.manage"><WarehouseFormPage /></RequirePermission>} />
        <Route path="inventra/warehouses/types" element={<RequirePermission permission="inventra.view"><WarehouseTypesPage /></RequirePermission>} />
        <Route path="inventra/warehouses/:id" element={<RequirePermission permission="inventra.view"><WarehouseDetailPage /></RequirePermission>} />
        <Route path="inventra/warehouses/:id/edit" element={<RequirePermission permission="warehouse.manage"><WarehouseFormPage /></RequirePermission>} />
        <Route path="inventra/lots" element={<RequirePermission permission="inventra.view"><LotListPage /></RequirePermission>} />
        <Route path="inventra/lots/new" element={<RequirePermission permission="lot.create"><LotFormPage /></RequirePermission>} />
        <Route path="inventra/lots/:id" element={<RequirePermission permission="inventra.view"><LotDetailPage /></RequirePermission>} />
        <Route path="inventra/lots/:id/edit" element={<RequirePermission permission="lot.edit"><LotFormPage /></RequirePermission>} />
        <Route path="inventra/labels/:kind/:id" element={<RequirePermission permission="label.print"><LabelPrintPage /></RequirePermission>} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
