/** Logotipo: corvo (símbolo) e nome. O corvo é decorativo, então o nome fica como texto para leitores de tela. */
export function Brand() {
  return (
    <div className="brand">
      <img src="/korvia-logo.svg" alt="" width={32} height={32} />
      <span className="brand-name">Korvia</span>
    </div>
  );
}
