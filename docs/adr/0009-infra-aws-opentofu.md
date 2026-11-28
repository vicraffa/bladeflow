# 0009 — AWS sa-east-1 com OpenTofu; ECS Fargate sem NAT

**Status:** Substituído por [ADR-0014](0014-infra-vps-hostinger.md) · **Data:** 2026-11-28

## Contexto
A SPEC fixa AWS, RDS MySQL e o painel em S3 + CloudFront. Os dados ficam em São Paulo (P10). Na fase pessoal, tudo roda numa conta pessoal e precisa poder ser recriado na conta do cliente (P08), com custo baixo.

## Decisão
- **OpenTofu** (compatível com Terraform), com módulos em `infra/modulos` e um diretório por ambiente; estado em S3 com lock nativo.
- API em **ECS Fargate** atrás de um ALB com certificado ACM; RDS MySQL 8.4 em sub-rede privada; painel em S3 privado + CloudFront com OAC; segredos no SSM Parameter Store; logs e alarmes no CloudWatch.
- Tarefa Fargate em sub-rede pública com IP público (aceitando só o ALB), sem NAT Gateway.
- Deploy pelo GitHub Actions com OIDC.

## Alternativas consideradas
- **AWS CDK**: mesma linguagem dos fronts, mas preso à AWS e ao CloudFormation.
- **EC2 com Docker**: mais barato, mas o sistema operacional e os patches ficam por nossa conta.
- **NAT Gateway com a tarefa em sub-rede privada**: mais isolado, mas é o maior custo fixo de um ambiente pequeno; o security group restrito dá a proteção necessária agora.

## Consequências
- Recriar o ambiente na conta do cliente = novo diretório em `ambientes/` + `tofu apply`.
- Revisar a decisão do NAT quando houver produção com dados reais e requisitos de rede mais estritos.

> **Nota (2026-11-28):** o banco passou a ser RDS PostgreSQL ([ADR-0011](0011-postgresql-e-invariantes-no-banco.md)); o restante desta decisão não muda.
