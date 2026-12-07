# Testes do sistema

Testes feitos manualmente no PowerShell em 07/12/2026.

## Como iniciar

Abra dois terminais. No primeiro:

```powershell
cd catalog
mvn quarkus:dev
```

No segundo:

```powershell
cd loans
mvn quarkus:dev
```

## Resultados

| Teste | Resultado |
|---|---|
| Verificar se os serviços estão ativos | Passou: health `UP` |
| Cadastrar e consultar um livro | Passou |
| Criar usuário e fazer login | Passou |
| Listar livros pelo serviço de empréstimos | Passou |
| Fazer empréstimo e devolver o livro | Passou |
| Acessar `/loans` sem token | Passou: retornou `401` |
| Cadastrar livro sem título | Passou: retornou `400` |

Após a devolução, o livro ficou disponível novamente (`loaned: false`). Os IDs podem mudar quando os testes forem executados novamente.
