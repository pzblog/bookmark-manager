package com.bookmark.controller;

import com.bookmark.common.result.Result;
import com.bookmark.dto.request.ImportConfirmRequest;
import com.bookmark.service.ImportService;
import com.bookmark.vo.ImportPreviewVO;
import com.bookmark.vo.ImportResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/import")
@RequiredArgsConstructor
public class ImportController {

    private final ImportService importService;

    @PostMapping("/chrome/preview")
    public Result<ImportPreviewVO> preview(@RequestParam("file") MultipartFile file) {
        return Result.success(importService.preview(file));
    }

    @PostMapping("/chrome/confirm")
    public Result<ImportResultVO> confirm(@Validated @RequestBody ImportConfirmRequest request) {
        return Result.success(importService.confirm(request));
    }
}
