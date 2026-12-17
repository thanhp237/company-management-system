import { useState } from "react";
import { NavLink, Outlet, useLocation } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";
import { LEGACY_BASE_URL } from "../config";
import { MENU } from "./menu";

export default function AppLayout() {
  const { me, logout } = useAuth();
  const location = useLocation();
  const [mobileOpen, setMobileOpen] = useState(false);
  const role = me?.role ?? "";
  const groups = MENU.filter((g) => g.roles.includes(role))
    .map((g) => ({ ...g, links: g.links.filter((l) => l.roles.includes(role)) }))
    .filter((g) => g.links.length > 0);
  const activeGroup = groups.find((g) => g.links.some((l) => l.to && location.pathname.startsWith(l.to)))?.label;
  const [open, setOpen] = useState<Record<string, boolean>>({});
  const isOpen = (label: string) => open[label] ?? label === activeGroup;

  return (
    <div className="app-shell">
      <header className="app-topbar">
        <button className="app-burger" type="button" aria-label="Mở menu" onClick={() => setMobileOpen((v) => !v)}>
          <i className="fas fa-bars" />
        </button>
        <span className="app-brand">
          <i className="fas fa-building" /> CompanyMS
        </span>
        <div className="app-user">
          <span className="app-user-name">
            <strong>{me?.fullName || me?.username}</strong>
            <small>{me?.roleName || me?.role}</small>
          </span>
          <button type="button" className="inv-btn" onClick={logout}>
            <i className="fas fa-right-from-bracket" /> <span className="d-none d-sm-inline">Đăng xuất</span>
          </button>
        </div>
      </header>

      <aside className={`app-sidebar${mobileOpen ? " open" : ""}`} onClick={(e) => (e.target as HTMLElement).closest("a") && setMobileOpen(false)}>
        <nav className="sidebar-nav">
          {groups.map((group) => (
            <div key={group.label} className="sidebar-group">
              <button
                type="button"
                className={`sidebar-link sidebar-toggle${group.label === activeGroup ? " active" : ""}`}
                aria-expanded={isOpen(group.label)}
                onClick={() => setOpen((o) => ({ ...o, [group.label]: !isOpen(group.label) }))}
              >
                <i className={`fas ${group.icon}`} />
                <span>{group.label}</span>
                <i className="fas fa-chevron-down sidebar-chevron" />
              </button>
              {isOpen(group.label) && (
                <div className="sidebar-submenu">
                  {group.links.map((link) =>
                    link.to ? (
                      <NavLink key={link.label} to={link.to}>
                        {link.label}
                      </NavLink>
                    ) : (
                      <a key={link.label} href={`${LEGACY_BASE_URL}${link.legacy}`} title="Màn hình cũ – chưa chuyển sang React">
                        {link.label} <i className="fas fa-arrow-up-right-from-square legacy-icon" />
                      </a>
                    ),
                  )}
                </div>
              )}
            </div>
          ))}
        </nav>
      </aside>
      {mobileOpen && <div className="app-backdrop" onClick={() => setMobileOpen(false)} />}

      <main className="app-main">
        <div className="management-page">
          <Outlet />
        </div>
      </main>
    </div>
  );
}
