package san.investment.front.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class SeoConfig {

    private String baseUrl;
    private String siteName;
    private String siteDescription;

    // 검색엔진 사이트 소유 확인 코드 (비어 있으면 메타 태그를 출력하지 않음)
    // 재빌드 없이 실행 옵션으로 지정 가능: -Dapp.google-site-verification=... / -Dapp.naver-site-verification=...
    private String googleSiteVerification;
    private String naverSiteVerification;
}
