import useLoginForm from "./model/useLoginForm";
import LoginView from "./LoginView";

/** Authentication controller: owns state and submits; LoginView only renders. */
export default function Login(props) {
  return <LoginView form={useLoginForm(props)} />;
}
