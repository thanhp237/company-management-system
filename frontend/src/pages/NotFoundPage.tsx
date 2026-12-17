import { Link } from "react-router-dom";
import { Empty } from "../components/ui";

export default function NotFoundPage({ forbidden = false }: { forbidden?: boolean }) {
  return (
    <div className="inv-card">
      <Empty icon={forbidden ? "fa-lock" : "fa-compass"}>
        {forbidden ? "Bạn không có quyền truy cập trang này." : "Không tìm thấy trang."} <Link to="/">Về trang chính</Link>
      </Empty>
    </div>
  );
}
