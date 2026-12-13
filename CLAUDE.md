# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

This is a Spring Boot 3.5.7 web application serving as the front-end for an investment company homepage. It uses server-side rendering with Thymeleaf to display company information, portfolios, and navigation menus. The application runs on port 8090 and connects to a MariaDB database.

## Build and Run Commands

### Building the Application
```bash
./gradlew clean build
```

### Running with Different Profiles
```bash
# Local environment (default)
./gradlew bootRun

# Production environment
./gradlew bootRun -Pprofile=prod
```

### Building with Specific Profile
```bash
./gradlew clean build -Pprofile=prod
```

> No `src/test` directory — there are no tests. Verify changes by running the app or checking the live site (see Post-deploy checks).
> Gradle wrapper 9.2.1, Java toolchain 17 (admin uses Gradle 8.14.3, which needs JDK 17 as `JAVA_HOME`).

### Cleaning Generated Files
```bash
# Removes QueryDSL Q-classes from src/main/generated
./gradlew clean
```

## Required Environment Variables

The application requires the following environment variables to be set:

- `MARIADB_URL` - MariaDB connection URL (format: `host:port/database`)
- `MARIADB_USERNAME` - Database username
- `MARIADB_PASSWORD` - Database password
- `FILE_SAVE_URL` - Base directory path for uploaded files

## Architecture Overview

### Multi-Module Structure

This application depends on a shared common module:
- **Dependency**: `san.investment:investment-homepage-common:1.0` (installed in mavenLocal)
- **Provides**: Shared entities (Company, Menu, Portfolio, PortfolioMain, PortfolioNews), enums (DataStatus, PortfolioType), exceptions (CustomException, ExceptionCode), and ApiResponseDto
- **Component Scanning**: Both `san.investment.front` and `san.investment.common` packages
- **Entity Scanning**: Entities are in `san.investment.common.entity` package
- **Prerequisite**: `cd ../common && ./gradlew clean build publishToMavenLocal`

### Layered Architecture

The application follows a clean layered MVC architecture:

**Controller Layer** (`controller/`)
- **View Controllers** (`controller/view/`): Return Thymeleaf template names for server-side rendering
- **API Controllers** (`controller/api/`): RESTful endpoints under `/v1/api` for AJAX requests
- Controllers populate Model objects with DTOs for template rendering
- Use `@Controller` for view controllers, `@RestController` for API endpoints

**Service Layer** (`service/`)
- Business logic and data transformation
- Uses `@Transactional(readOnly = true)` for read operations
- Converts entity objects to DTOs
- Handles file path conversion using `FileUtil`

**Repository Layer** (`repository/`)
- Extends `JpaRepository` from Spring Data JPA
- Uses method name derivation for simple queries (e.g., `findByDataStatusOrderByOrderNumAsc`)
- Custom repositories use QueryDSL with `JPAQueryFactory` for complex queries
- Custom repository pattern: interface `XxxCustomRepository` + implementation `XxxRepositoryImpl`
- Return `Optional` for single results, `Optional<List>` for collections

**DTO Layer** (`dto/`)
- Response DTOs for transferring data to templates
- All DTOs use Lombok (`@Builder`, `@Getter`, `@NoArgsConstructor`, `@AllArgsConstructor`)
- Decouples entity structure from view requirements

### Configuration

**Profile-Based Configuration**:
- Profiles: `local` and `prod`
- Profile-specific configs in `src/main/resources/{profile}/`
- Each profile has its own `application.yml` and `logback-spring.xml`
- Profile selection via Gradle: `-Pprofile=prod` (defaults to `local`)

**Key Configuration Classes**:
- `BeanConfig`: Explicit HikariCP datasource configuration
- `JpaConfig`: Enables JPA auditing
- `QueryDSLConfig`: Provides `JPAQueryFactory` bean for type-safe queries
- `WebMvcConfig`: Maps `/uploads/**` URL pattern to file system for serving uploaded files
- `SeoConfig`: `@ConfigurationProperties(prefix = "app")` — binds `app.base-url`, `app.site-name`, `app.site-description` from `application.yml`

## SEO

- View controllers add SEO attributes to the Model: `pageTitle`, `pageDescription`, `canonicalUrl`, and optionally `ogImage` (portfolio detail, when an image exists)
- `SeoModelAdvice` (`@ControllerAdvice` for `ViewController`) adds `baseUrl` (= `app.base-url`), `googleSiteVerification`, `naverSiteVerification` to every view model
- Search engine ownership verification: `app.google-site-verification` / `app.naver-site-verification` (empty by default → meta tag not rendered). Can be set without rebuilding via JVM option, e.g. `-Dapp.naver-site-verification=CODE`
- Pages excluded from search set `model.addAttribute("noindex", true)` → header renders `<meta name="robots" content="noindex, nofollow">` and omits canonical (used by the business card page)
- Favicons: `static/favicon.ico` (16/32/48), `static/images/favicon-32x32.png`, `static/apple-touch-icon.png` (180, white background), linked in `fragments/header.html`
- Use Thymeleaf comments (`<!--/* ... */-->`) in templates so notes don't appear in the page source
- Thymeleaf `th:if` treats an empty string as true — use `th:unless="${#strings.isEmpty(x)}"` for optional config values
- `fragments/header.html` renders `<title>` and Open Graph meta tags from these attributes, with fallbacks (`'San Investment'`; `baseUrl` for canonical/`og:url`; company logo for `og:image`, prefixed with `baseUrl` when it is a relative `/uploads/...` path so SNS previews get an absolute URL)
- Production runs behind nginx (HTTPS terminated there); `server.forward-headers-strategy: native` makes redirects such as `/` → `/main` use `https://`
- `SitemapController` serves `GET /sitemap.xml`: fixed pages (`/main`, `/portfolio`, `/history`) plus every progress/completed portfolio detail page, built from `app.base-url`
- `static/robots.txt` allows all, disallows `/v1/api/`, and points to the sitemap
- When adding a new view route, set the SEO attributes in the controller and add the URL to `SitemapController` if it should be indexed

## View Routes

| URL | Controller Method | Template | `data-page` |
|-----|------------------|----------|-------------|
| `/` | `HomeController.home()` | redirect to `/main` | — |
| `/main` | `ViewController.main()` | `main.html` | (none) |
| `/portfolio` | `ViewController.portfolio()` | `portfolio.html` | `portfolio` |
| `/history` | `ViewController.history()` | `portfolio_history.html` | `portfolio-history` |
| `/portfolio/{portfolioNo}` | `ViewController.portfolioDetail()` | `portfolio_detail.html` | `portfolio-detail` |
| `/business/card/verify?id=` | `ViewController.verifyBusinessCard()` | redirect to `/business/card?id=` if valid, else `/main` | — |
| `/business/card?id=` | `ViewController.businessCard()` | `business_card.html` | (none) |
| `/sitemap.xml` | `SitemapController.sitemap()` | XML (`@ResponseBody`) | — |

**Business Card**: `id` is a Base64-encoded company ID. `CompanyService.verifyBusinessCard()` decodes it and checks existence; `findCompanyById()` decodes and loads the company (throws `CustomException(NOT_FOUND_COMPANY)` if invalid). The template shows `company.businessCard1` / `businessCard2` (front/back images).

**Portfolio Detail**: the first page of news (page 1, size 10) is rendered server-side via `portfolioNewsPage` (`PageResponseDto`) and `portfolioNewsList`; later pages and searches go through the news API.

## API Endpoints

### Portfolio Search API
- **Endpoint**: `GET /v1/api/portfolio/list`
- **Parameters**:
  - `portfolioType`: "P" (progress) or "C" (completed)
  - `searchType`: "portfolioTitle"
  - `keyword`: Search keyword (required parameter, but may be an empty string for all results)
- **Response**: JSON wrapped in `ApiResponseDto` (list of `PortfolioResDto`)

### Portfolio News Search API (paginated)
- **Endpoint**: `GET /v1/api/portfolio/news/list`
- **Parameters**:
  - `portfolioNo`: Portfolio ID (required)
  - `searchType`: "newsTitle" or "newsAgency" (optional; empty searches both)
  - `keyword`: Search keyword (optional)
  - `page`: 1-based page number (default `1`)
  - `size`: page size (default `10`)
- **Response**: `PageResponseDto<PortfolioNewsResDto>` wrapped in `ApiResponseDto`

### PageResponseDto (`dto/common/`)
- Fields: `list`, `page`, `size`, `totalElements`, `totalPages`, `startPage`, `endPage`, `hasPrev`, `hasNext`, `isFirst`, `isLast`
- Build with `PageResponseDto.of(list, page, size, totalElements)`: clamps `page` into `1..totalPages` (`totalPages` is at least 1) and computes a 5-page block (`startPage`–`endPage`)

**Response Structure Note**: API responses can be either array `[...]` or object with nested array `{data: [...]}` or `{list: [...]}`. Frontend JavaScript handles both formats.

## Template Structure

**Thymeleaf Fragment-Based Design**:
- Reusable fragments in `templates/fragments/`:
  - `common.html`: nav (mobile), logo (header), header (desktop navigation)
  - `header.html`: HTML head section
  - `footer.html`: Footer content
  - `scripts.html`: Common JavaScript includes
- Page templates: `main.html`, `portfolio.html`, `portfolio_history.html`, `portfolio_detail.html`, `business_card.html`
- Fragments are composed using `th:replace`

**Page Identification Pattern**:
- Each page template uses `data-page` attribute on `<body>` tag
- JavaScript uses `document.body.dataset.page` to identify current page and conditionally execute page-specific code
- Pattern: `if (currentPage === "portfolio") { ... }`

## Frontend Architecture

**Single-file approach**: All JS in `static/js/common.js`, all CSS in `static/css/common.css`.

**Key Frontend Features**:
1. **Portfolio Search** (portfolio.html, portfolio_history.html)
   - Triggered by Enter key or search button click
   - Dynamic card rendering via `createCardElement()` and `renderCards()`
   - Determines `portfolioType` ("P" or "C") based on current page

2. **News Search** (portfolio_detail.html)
   - Filter dropdown: all, newsTitle, newsAgency
   - Dynamic table rendering via `renderNewsTable()`
   - Pagination in `#performance-pagination` (prev / page numbers / next `.pagination-btn` buttons); current and total pages kept in its `data-current-page` / `data-total-pages`; hidden when there are no results
   - Portfolio ID read from `<body th:data-portfolio-no>`

3. **Card Animation System**
   - Uses IntersectionObserver for scroll-based reveal animations
   - Cards have `is-reveal-init` class initially, `is-visible` class when in viewport
   - Staggered animation delays via `--reveal-delay` CSS custom property

4. **Navigation**
   - Mobile hamburger menu toggle
   - Desktop horizontal scrollable navigation with drag support
   - Active state management based on `data-page` attribute

**Card Styling** (CSS):
- `.card-date`: Small date text above title (portfolio pages)
- `.card-title`: Main title text (portfolio pages)
- `.card-title-date`: Date-only display (main page variation)
- All use absolute positioning over card images; hover color `#6a0dad` (purple)

## Enums

**SearchType** (`enums/SearchType.java`):
- `PORTFOLIO_TITLE("portfolioTitle")` — portfolio title search
- `NEWS_TITLE("newsTitle")` — news article title search
- `NEWS_AGENCY("newsAgency")` — news agency name search
- Static method: `findSearchType(String key)` returns matching enum or null

## Domain Structure

**Company**: Company info display (logo, main image, address, business card images)
- `CompanyRepository` → `CompanyService` → `CompanyResDto`
- Regular pages use the fixed ID `ApiConstants.COMPANY_ID = 1`; the business card page uses a Base64-encoded ID from the query string

**Menu**: Navigation menu items
- `MenuRepository` → `MenuService` → `MenuResDto`

**Portfolio**: Project portfolio display with search
- `PortfolioRepository` (+ `PortfolioCustomRepository`) → `PortfolioService` → `PortfolioResDto`
- `PortfolioMainRepository` (+ `PortfolioMainCustomRepository`) → featured portfolios on main page → `PortfolioMainResDto`
- `PortfolioNewsRepository` (+ `PortfolioNewsCustomRepository`) → news articles per portfolio → `PortfolioNewsResDto`

## Working with QueryDSL

QueryDSL is actively used in custom repository implementations:

1. Q-classes are generated in `src/main/generated/` during compilation
2. Annotation processors configured in `build.gradle` for Jakarta persistence
3. `JPAQueryFactory` bean available for injection
4. Q-classes are automatically cleaned on `./gradlew clean`
5. Existing implementations: `PortfolioRepositoryImpl`, `PortfolioMainRepositoryImpl`, `PortfolioNewsRepositoryImpl`
6. Pattern: null-safe `BooleanExpression` predicates for dynamic query building

## Database Configuration

- **ORM**: Spring Data JPA with Hibernate
- **Driver**: MariaDB JDBC Client
- **Connection Pool**: HikariCP (minimum 5 connections, 60s idle timeout)
- **Schema Management**: `ddl-auto: none` - no automatic schema generation
- **Open-in-view**: `false` - prevents lazy loading in views
- **SQL Logging**: DEBUG level for Hibernate SQL, TRACE for bind parameters and results

## File Upload Handling

- Max file size: 500MB
- Uploaded files served via `/uploads/**` endpoint
- Category directories: `company/`, `portfolio/`
- `FileUtil.convertToWebPath()` converts file system paths to web-accessible URLs
- Portfolio images use fallback: `/images/default-portfolio.svg` when `portfolioImgUrl` is null

## Production Infrastructure

The front (this app) and admin share one production server.

**Request path**: KT router → Synology NAS (Container Manager) → Ubuntu 22.04 container `WEB-NEW` → nginx 1.18 → Spring apps (front `:8090`, admin `:8080`)

| Item | Value |
|------|-------|
| Domains | `saninvestment.kr` (front), `admin.saninvestment.kr` (admin), `www.saninvestment.kr` (301 → `https://saninvestment.kr`, path/query kept) |
| Router port forwarding | external 80 → NAS `172.30.1.86:8090`, external 443 → NAS `8443` |
| Container ports | NAS 8090 → container 80, NAS 8443 → container 443 |
| Container image | `web-new:20261212` (committed from the previous container when adding 443) |
| Container mounts | `/volume1/docker/san` → `/home/san`, `/volume1/docker/letsencrypt` → `/etc/letsencrypt` |
| Container start | restart `always`, Cmd `/home/san/shell/startup.sh` (starts both jars with `nohup`, ends with `tail -f /dev/null` to keep the container alive) |
| nginx config | `/etc/nginx/sites-available/default` (backups in `/home/san/nginx/`) |

**nginx notes**:
- Port 80 server blocks redirect to HTTPS (added by certbot); `www` redirects straight to `https://saninvestment.kr` in one hop
- The 443 front block's `server_name` is only `saninvestment.kr`; a separate 443 block handles `www` with `return 301`
- The admin 443 block has `client_max_body_size 500M;` (matches the app's upload limit)
- `robots.txt` is served by the app (`static/robots.txt`), not by an nginx `location`
- After editing: `nginx -t && nginx -s reload`

**TLS certificate** (Let's Encrypt, certbot 1.21 `--nginx` plugin):
- One certificate covers `saninvestment.kr`, `www.saninvestment.kr`, `admin.saninvestment.kr` (issued 2026-12-12, expires 2027-03-12)
- Stored in the NAS volume mounted at `/etc/letsencrypt`, so it survives container recreation
- Auto-renewal: DSM Task Scheduler task `certbot-renew`, daily 03:30, user root:
  `/usr/local/bin/docker exec WEB-NEW certbot renew --quiet --deploy-hook "nginx -s reload"`
- Without a TTY, `certbot renew` sleeps a random delay (up to 8 minutes) before running; a second run during that time fails with "Another instance of Certbot is already running"
- Check: `sudo docker exec WEB-NEW certbot certificates`, `sudo docker exec -it WEB-NEW certbot renew --dry-run`

**Deploying**: build with `./gradlew clean build -Pprofile=prod` (admin needs `JAVA_HOME` set to JDK 17), replace the jar on the server, and restart the app. Both apps need `server.forward-headers-strategy: native` to work behind nginx.

**Post-deploy checks**: `curl -sI http://saninvestment.kr/` (→ https), `curl -sI https://www.saninvestment.kr/x?y=1` (→ 301 non-www, path kept), `curl -s https://saninvestment.kr/main | grep -E 'canonical|og:|verification'`, `curl -s https://saninvestment.kr/sitemap.xml`

**Server shell gotchas**:
- Synology/container shell: use `tail -n 5` with multiple files; use `grep -R` (not `-r`) so the `sites-enabled` symlink is followed
- After recreating a container (rename old + `docker commit`), Container Manager may show the old one under the name; delete the old container to refresh it

**Search engines**:
- Google Search Console: property registered, `https://saninvestment.kr/sitemap.xml` submitted (status was "가져올 수 없음" right after submission on 2026-12-12 although the sitemap returns 200 to Googlebot; URL inspection of `/main` passed)
- Naver Search Advisor: ownership verified with the `naver-site-verification` meta tag (`app.naver-site-verification` in prod `application.yml`)

## Change History

**2026-12-12 ~ 2026-12-13: HTTPS migration and search engine registration**
- HTTPS (cert, container 443, router, auto-renewal); admin 403 fix + Secure cookie; front SEO (https URLs, og:image, noindex, favicons, verification tags); nginx www→non-www 301

**Open items** (not done yet):
- Check the Search Console sitemap status and Naver indexing after 1–2 weeks
- Optional: Organization JSON-LD with `alternateName` "산인베스트먼트", Korean intro text on the main page, Naver SmartPlace, `noindex` for admin
- Cleanup once stable: old jar backups (`*.bak-20261212`), nginx backups in `/home/san/nginx/`, the stopped `WEB` container
- Security check: whether router port 3306 (MariaDB) is exposed externally

## Important Notes

- This is a **hybrid application**: server-side rendering for initial page load, with AJAX API calls for dynamic content (search)
- All entities come from the shared `investment-homepage-common` module — they are not in this repository
- Logs are written to `${HOME_DIR}/logs/front.log`, rolled daily to `.zip` (configured in `logback-spring.xml`)
- Constructor-based dependency injection via Lombok `@RequiredArgsConstructor`

# 자동 수정대신 제시 방향을 제공하고 내가 요청할때만 수정 진행
