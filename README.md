# BibliotecaRestClient
Sistema de biblioteca feito com dois micro serviços em Quarkus, que se comunicam por REST Client.

- **catalog** (porta 9080): cuida dos livros.
- **loans** (porta 9081): cuida dos usuários, do login com JWT e dos empréstimos. Para emprestar e devolver, chama o catalog.
- Cada serviço salva seus dados em um banco H2 separado. Os arquivos `catalog-db.mv.db` e `loans-db.mv.db` são criados nas pastas dos serviços.

## Endpoints

catalog:

- POST /books: cadastra um livro (título, autor e categoria)
- GET /books: lista os livros (pode filtrar com `?title=` ou `?category=`)
- GET /books/{id}: busca um livro
- PUT /books/{id}/loan: marca como emprestado
- PUT /books/{id}/return: marca como devolvido

loans:

- POST /users: cadastra um usuário
- POST /auth/login: faz login e devolve o token
- GET /loans/books: lista os livros do catalog
- GET /loans: lista os empréstimos (pode filtrar com `?borrower=`)
- POST /loans: cria um empréstimo (guarda a data do empréstimo)
- PUT /loans/{id}/return: devolve um empréstimo (guarda a data da devolução)

Os endpoints de `/loans` exigem o token do login, enviado no cabeçalho `Authorization: Bearer <token>`.

## Tratamento de erros e tolerância a falhas

- Os POST validam o corpo: campos obrigatórios faltando retornam 400; e-mail repetido retorna 409; livro inexistente retorna 404.
- O cadastro de usuário não devolve a senha.
- O loans chama o catalog com `@Timeout` e `@Fallback` (SmallRye Fault Tolerance). Se o catalog estiver fora do ar, o loans responde 503 em `GET /loans/books`, `POST /loans` e `PUT /loans/{id}/return`. Se a comunicação falhar depois de o catalog reservar o livro, o loans tenta desfazer a reserva (limitação: o catalog não guarda quem reservou, então esse desfazer não é à prova de pedidos simultâneos).
- Os serviços registram operações importantes e erros de comunicação, sem registrar senhas ou tokens.
- Os dois serviços expõem health checks em `/q/health/ready` e métricas Prometheus em `/q/metrics`.
