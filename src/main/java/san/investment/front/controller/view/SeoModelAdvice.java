package san.investment.front.controller.view;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import san.investment.front.config.SeoConfig;

/**
 * 모든 화면(ViewController)에 SEO 공통 값을 Model 로 제공
 * - baseUrl : canonical / og:url 기본값, og:image 절대 경로 생성에 사용 (fragments/header.html)
 * - googleSiteVerification / naverSiteVerification : 검색엔진 소유 확인 메타 태그 값 (비어 있으면 미출력)
 */
@ControllerAdvice(assignableTypes = ViewController.class)
@RequiredArgsConstructor
public class SeoModelAdvice {

    private final SeoConfig seoConfig;

    @ModelAttribute("baseUrl")
    public String baseUrl() {
        return seoConfig.getBaseUrl();
    }

    @ModelAttribute("googleSiteVerification")
    public String googleSiteVerification() {
        return seoConfig.getGoogleSiteVerification();
    }

    @ModelAttribute("naverSiteVerification")
    public String naverSiteVerification() {
        return seoConfig.getNaverSiteVerification();
    }
}
