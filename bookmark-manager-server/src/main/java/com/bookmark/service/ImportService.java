package com.bookmark.service;

import com.bookmark.dto.request.ImportConfirmRequest;
import com.bookmark.vo.ImportPreviewVO;
import com.bookmark.vo.ImportResultVO;
import org.springframework.web.multipart.MultipartFile;

public interface ImportService {

    ImportPreviewVO preview(MultipartFile file);

    ImportResultVO confirm(ImportConfirmRequest request);
}
