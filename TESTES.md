# Testes do sistema

Testes manuais feitos pelo PowerShell em 07/12/2026, usando Java 21 e Maven 3.9.9.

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

## Links da API

Com os serviços ligados, estes são alguns endereços da API:

- Catálogo: http://localhost:9080/books
- Livros pelo serviço de empréstimos: http://localhost:9081/loans/books
- Status do catálogo: http://localhost:9080/q/health/ready
- Status dos empréstimos: http://localhost:9081/q/health/ready

`/loans/books` exige token, então use PowerShell ou Postman para acessá-lo. O sistema não tem uma página visual ou Swagger; para operações de cadastro, login, empréstimo e devolução (POST/PUT), use PowerShell ou Postman.

## Casos testados

| Requisição / ação | Resultado |
|---|---|
| `GET /q/health/ready` nas duas portas | Passou: os serviços e bancos responderam `UP` |
| `POST /books` com título e autor | Passou: livro criado, `loaned: false` |
| `GET /books/2` e busca por título | Passou: livro encontrado |
| `POST /users` com nome, e-mail e senha | Passou: usuário criado; senha não apareceu na resposta |
| `POST /auth/login` com as credenciais cadastradas | Passou: login realizado |
| `GET /loans/books` com token | Passou: livros do catálogo apareceram |
| `POST /loans` para o livro id 2 | Passou: empréstimo id 1 criado com `returned: false` |
| `GET /loans` com token | Passou: empréstimo apareceu na lista |
| `PUT /loans/1/return` com token | Passou: resposta mostrou `returned: true` |
| Consultar o livro após a devolução | Passou: `loaned: false` |
| `GET /loans` sem token | Passou: retornou `401` |
| `POST /books` sem título | Passou: retornou `400` |

## Observações

O banco já tinha um livro de teste com o mesmo título, por isso a busca mostrou mais de um resultado. Os IDs podem mudar quando os testes forem repetidos. Não foram guardados tokens nem senhas neste arquivo.
