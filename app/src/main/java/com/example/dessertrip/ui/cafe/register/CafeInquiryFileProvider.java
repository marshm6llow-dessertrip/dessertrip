package com.example.dessertrip.ui.cafe.register;

import androidx.core.content.FileProvider;

/**
 * 카페 등록 문의 메일에 사진을 첨부할 때 쓰는 파일 공유 통로.
 * 다른 기능이 나중에 FileProvider 를 추가해도 겹치지 않도록 이 기능 전용 클래스로 따로 둔다.
 */
public class CafeInquiryFileProvider extends FileProvider { }
