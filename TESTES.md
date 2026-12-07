# Testes do sistema

Testes manuais feitos em 06/12/2026.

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

Testes feitos em 07/12/2026, depois de acrescentar a categoria do livro e as datas do empréstimo (com os bancos em memória):

| Requisição / ação | Resultado |
|---|---|
| `POST /books` com título, autor e categoria | Passou: livro criado com a `category` enviada |
| `GET /books?category=romance` | Passou: voltou só o livro de categoria Romance |
| `POST /loans` com token | Passou: empréstimo criado com `loanDate` de hoje e `returnDate: null` |
| `PUT /loans/1/return` com token | Passou: `returnDate` preenchida e `returned: true` |

