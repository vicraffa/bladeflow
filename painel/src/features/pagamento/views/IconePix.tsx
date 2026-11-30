// Ícone do Pix. O do Figma é provisório (um losango) e design.md pede o símbolo oficial do
// manual de marca do Banco Central. PROVISÓRIO: este desenho simplificado (quatro losangos
// encaixados, em traço, na cor do texto) precisa ser trocado pelo SVG oficial do manual antes
// de ir para produção — anotado como pendência no ADR-0019.
export function IconePix({ className }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={2}
      strokeLinejoin="round"
      className={className}
      aria-hidden
    >
      <path d="M12 3l3.5 3.5L12 10 8.5 6.5z" />
      <path d="M12 14l3.5 3.5L12 21l-3.5-3.5z" />
      <path d="M3 12l3.5-3.5L10 12l-3.5 3.5z" />
      <path d="M14 12l3.5-3.5L21 12l-3.5 3.5z" />
    </svg>
  )
}
