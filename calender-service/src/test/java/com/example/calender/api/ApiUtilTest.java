package com.example.calender.api;

import org.junit.jupiter.api.Test;
import org.springframework.web.context.request.NativeWebRequest;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApiUtilTest {

    @Test
    void testConstructor() {
        new ApiUtil();
    }

    @Test
    void testSetExampleResponse() throws IOException {
        NativeWebRequest request = mock(NativeWebRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter stringWriter = new StringWriter();
        PrintWriter writer = new PrintWriter(stringWriter);

        when(request.getNativeResponse(HttpServletResponse.class)).thenReturn(response);
        when(response.getWriter()).thenReturn(writer);

        String contentType = "application/json";
        String example = "{\"message\":\"success\"}";
        ApiUtil.setExampleResponse(request, contentType, example);

        verify(response).setCharacterEncoding("UTF-8");
        verify(response).addHeader("Content-Type", contentType);
        assertEquals(example, stringWriter.toString());
    }

    @Test
    void testSetExampleResponseThrowsIOException() throws IOException {
        NativeWebRequest request = mock(NativeWebRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);

        when(request.getNativeResponse(HttpServletResponse.class)).thenReturn(response);
        when(response.getWriter()).thenThrow(new IOException());

        assertThrows(RuntimeException.class, () -> {
            ApiUtil.setExampleResponse(request, "application/json", "{}");
        });
    }
}
