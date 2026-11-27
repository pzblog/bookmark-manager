package com.bookmark.controller;

import com.bookmark.common.result.Result;
import com.bookmark.service.FaviconService;
import com.bookmark.vo.FaviconPreviewVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/favicon")
@RequiredArgsConstructor
public class FaviconController {

    private final FaviconService faviconService;

    @GetMapping("/preview")
    public Result<FaviconPreviewVO> preview(@RequestParam String url) {
        return Result.success(faviconService.preview(url));
    }
}
