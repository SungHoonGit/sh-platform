package com.shplatform.companyinsight.api;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * SPA 라우트(`/map`, `/admin`, `/admin/nps`, `/companies/{id}`)를 index.html로 포워딩한다.
 */
@Controller
public class SpaFallbackController {

    @GetMapping({"/map", "/admin", "/admin/nps", "/companies/**"})
    public String forward() {
        return "forward:/index.html";
    }
}
