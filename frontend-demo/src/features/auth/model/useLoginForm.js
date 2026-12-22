import { useState } from "react";

export default function useLoginForm({ onLogin, onRegister }) {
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
    setLoading(true);
    setError("");
    setNotice("");
    try {
      if (mode === "register") {
        if (form.get("password") !== form.get("confirmPassword")) {
          throw new Error("Mật khẩu xác nhận chưa khớp.");
        }
        await onRegister({
          username: form.get("username"),
          fullName: form.get("fullName"),
          email: form.get("email"),
          password: form.get("password"),
        });
        formElement.reset();
        setNotice("Đăng ký thành công. Hãy đăng nhập bằng tài khoản Giám khảo của bạn.");
        setMode("login");
      } else {
        await onLogin({ username: form.get("username"), password: form.get("password") });
      }
    } catch (cause) {
      setError(cause.message);
    } finally {
      setLoading(false);
    }
  };

  return {
    mode, error, notice, loading, showPassword,
    passwordType: showPassword ? "text" : "password",
    switchMode,
    submit,
    togglePassword: () => setShowPassword((value) => !value),
  };
}
