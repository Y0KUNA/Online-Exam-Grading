import { useState } from "react";
import Button from "../components/Button";

export default function Login({ onLogin, onRegister }) {
  const [mode, setMode] = useState("login");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [loading, setLoading] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const switchMode = (nextMode) => {
    setMode(nextMode);
    setError("");
    setNotice("");
    setShowPassword(false);
  };
  const submit = async (event) => {
    event.preventDefault();
    const formElement = event.currentTarget;
    const form = new FormData(formElement);
    setLoading(true); setError(""); setNotice("");
    try {
      if (mode === "register") {
        if (form.get("password") !== form.get("confirmPassword")) throw new Error("Mật khẩu xác nhận chưa khớp.");
        await onRegister({ username: form.get("username"), fullName: form.get("fullName"), email: form.get("email"), password: form.get("password") });
        formElement.reset();
        setNotice("Đăng ký thành công. Hãy đăng nhập bằng tài khoản Giám khảo của bạn."); setMode("login");
      } else await onLogin({ username: form.get("username"), password: form.get("password") });
    } catch (cause) { setError(cause.message); } finally { setLoading(false); }
  };
  const passwordType = showPassword ? "text" : "password";
  return <main className="auth-page">
    <section className="auth-intro" aria-label="Giới thiệu hệ thống">
      <div className="auth-intro-content">
        <div className="auth-system-title">HỆ THỐNG QUẢN LÝ CHẤM THI</div>
      </div>
    </section>
    <section className="auth-panel">
      <div className="auth-panel-inner">
        {mode === "register" && <><p className="crumb">TẠO TÀI KHOẢN</p><h2>Thông tin giám khảo</h2></>}
        <form className="auth-form" onSubmit={submit}>
          {mode === "register" && <><label>Họ và tên<input name="fullName" required autoFocus placeholder="Nguyễn Văn A" /></label><label>Email <small>Không bắt buộc</small><input name="email" type="email" placeholder="giaokhao@truong.edu.vn" /></label></>}
          <label>Tên đăng nhập<input name="username" required autoFocus={mode === "login"} autoComplete="username" placeholder="Nhập tên đăng nhập" /></label>
          <label>Mật khẩu
            <span className="password-field"><input name="password" required type={passwordType} minLength="8" autoComplete={mode === "login" ? "current-password" : "new-password"} placeholder="Tối thiểu 8 ký tự" /><button type="button" onClick={() => setShowPassword((value) => !value)} aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}>{showPassword ? "Ẩn" : "Hiện"}</button></span>
          </label>
          {mode === "register" && <label>Xác nhận mật khẩu<input name="confirmPassword" required type={passwordType} minLength="8" autoComplete="new-password" placeholder="Nhập lại mật khẩu" /></label>}
          {notice && <p className="success" role="status">✓ {notice}</p>}
          {error && <p className="form-error" role="alert">{error}</p>}
          <Button type="submit" disabled={loading}>{loading ? "Đang xử lý…" : mode === "register" ? "Tạo tài khoản" : "Đăng nhập"}</Button>
        </form>
        {mode === "login" ? <button type="button" className="auth-link" onClick={() => switchMode("register")}>Chưa có tài khoản? <b>Đăng ký Giám khảo</b></button> : <button type="button" className="auth-link" onClick={() => switchMode("login")}>← Quay lại đăng nhập</button>}
      </div>
    </section>
  </main>;
}
