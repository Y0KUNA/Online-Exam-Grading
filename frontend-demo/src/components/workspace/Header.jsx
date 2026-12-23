export default function Header({ crumb, title, children, compact = false }) {
  return (
    <header className={`topbar${compact ? " topbar-compact" : ""}`}>
      <div>
        <p className="crumb">{crumb}</p>
        <h1>{title}</h1>
      </div>
      <div className="top-actions">{children}</div>
    </header>
  );
}
