import { useState, type FormEvent } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { homePathFor } from "../layout/menu";
import { Alert } from "../components/ui";
import { LEGACY_BASE_URL } from "../config";

export default function LoginPage() {
  const { me, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from;
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  if (me) return <Navigate to={from || homePathFor(me.role)} replace />;

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const current = await login(username.trim(), password);
      navigate(from || homePathFor(current.role), { replace: true });
    } catch (err) {
      setError(err instanceof Error ? err.message : "Đăng nhập không thành công");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-page">
      <form className="login-card" onSubmit={submit}>
        <div className="login-brand">
          <i className="fas fa-building" />
          <div>
            <strong>CompanyMS</strong>
            <small>CRM · Hàng hoá &amp; kho</small>
          </div>
        </div>
        <h1>Đăng nhập</h1>
        {error && <Alert tone="danger">{error}</Alert>}
        <label>
          <span>Tên đăng nhập</span>
          <input autoFocus autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} required />
        </label>
        <label>
          <span>Mật khẩu</span>
          <input type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </label>
        <button className="inv-btn primary w-100" type="submit" disabled={busy}>
          {busy ? <span className="spinner-border spinner-border-sm" /> : <i className="fas fa-right-to-bracket" />} Đăng nhập
        </button>
        <a className="login-help" href={`${LEGACY_BASE_URL}/forgot-password`}>
          Quên mật khẩu?
        </a>
      </form>
    </div>
  );
}
