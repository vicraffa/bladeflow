# 0008 — Painel React + Vite + shadcn/ui; app Expo Router; monorepo pnpm

**Status:** Aceito · **Data:** 2026-11-28

## Contexto
A SPEC fixa React no painel e React Native/Expo no app. Os dois usam o mesmo contrato e as mesmas regras de exibição (fuso, dinheiro).

## Decisão
- **Monorepo** com pnpm workspaces: `painel`, `app`, `pacotes/api-client`, `pacotes/dominio` (utilitários de data e dinheiro), `pacotes/config-eslint`.
- **Painel**: React, TypeScript strict, Vite, React Router, TanStack Query, react-hook-form + zod, **shadcn/ui + Tailwind**. SPA estática servida por S3 + CloudFront.
- **App**: Expo com Expo Router, TanStack Query, react-hook-form + zod, NativeWind, expo-secure-store, expo-notifications; EAS Build e EAS Update.

## Alternativas consideradas
- **Next.js no painel**: SSR é desnecessário para um painel autenticado e exige um servidor Node.
- **MUI / Ant Design**: mais componentes prontos, porém visual genérico e personalização mais difícil.
- **Repositórios separados**: o contrato e os utilitários compartilhados exigiriam publicar pacotes.

## Consequências
- Um `pnpm install` na raiz instala tudo; o CI usa o cache do pnpm.
- Os componentes do shadcn/ui passam a ser código nosso (atualização manual).
