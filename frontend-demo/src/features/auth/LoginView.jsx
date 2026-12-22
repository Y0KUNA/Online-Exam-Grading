import Button from "../../components/Button";

export default function LoginView({ form }) {
  const { mode, error, notice, loading, showPassword, passwordType, switchMode, submit, togglePassword } = form;
  const registering = mode === "register";
  return <main className="auth-page">
    <section className="auth-intro" aria-label="Giới thiệu hệ thống"><div className="auth-intro-content"><div className="auth-system-title">HỆ THỐNG QUẢN LÝ CHẤM THI</div></div></section>
    <section className="auth-panel"><div className="auth-panel-inner">
      {registering && <><p className="crumb">TẠO TÀI KHOẢN</p><h2>Thông tin giám khảo</h2></>}
      <form className="auth-form" onSubmit={submit}>
        {registering && <><label>Họ và tên<input name="fullName" required autoFocus placeholder="Nguyễn Văn A" /></label><label>Email <small>Không bắt buộc</small><input name="email" type="email" placeholder="giaokhao@truong.edu.vn" /></label></>}
        <label>Tên đăng nhập<input name="username" required autoFocus={!registering} autoComplete="username" placeholder="Nhập tên đăng nhập" /></label>
        <label>Mật khẩu<span className="password-field"><input name="password" required type={passwordType} minLength="8" autoComplete={registering ? "new-password" : "current-password"} placeholder="Tối thiểu 8 ký tự" /><button type="button" onClick={togglePassword} aria-label={showPassword ? "Ẩn mật khẩu" : "Hiện mật khẩu"}>{showPassword ? "Ẩn" : "Hiện"}</button></span></label>
        {registering && <label>Xác nhận mật khẩu<input name="confirmPassword" required type={passwordType} minLength="8" autoComplete="new-password" placeholder="Nhập lại mật khẩu" /></label>}
        {notice && <p className="success" role="status">✓ {notice}</p>}
        {error && <p className="form-error" role="alert">{error}</p>}
        <Button type="submit" disabled={loading}>{loading ? "Đang xử lý…" : registering ? "Tạo tài khoản" : "Đăng nhập"}</Button>
      </form>
      {registering ? <button type="button" className="auth-link" onClick={() => switchMode("login")}>← Quay lại đăng nhập</button> : <button type="button" className="auth-link" onClick={() => switchMode("register")}>Chưa có tài khoản? <b>Đăng ký Giám khảo</b></button>}
    </div></section>
  </main>;
}
