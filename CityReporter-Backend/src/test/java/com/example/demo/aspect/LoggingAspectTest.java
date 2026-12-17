//package com.example.demo.aspect;
//
//import org.aspectj.lang.ProceedingJoinPoint;
//import org.aspectj.lang.reflect.MethodSignature;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.mockito.Mockito;
//import org.springframework.http.ResponseEntity;
//
//import static org.junit.jupiter.api.Assertions.*;
//import static org.mockito.Mockito.*;
//
//public class LoggingAspectTest {
//
//    private LoggingAspect loggingAspect;
//    private ProceedingJoinPoint joinPoint;
//    private MethodSignature methodSignature;
//
//    @BeforeEach
//    void setUp() {
//        loggingAspect = new LoggingAspect();
//        joinPoint = mock(ProceedingJoinPoint.class);
//        methodSignature = mock(MethodSignature.class);
//
//        when(joinPoint.getSignature()).thenReturn(methodSignature);
//        when(methodSignature.getDeclaringType()).thenReturn((Class) com.example.demo.controller.IssueController.class);
//        when(methodSignature.getName()).thenReturn("getIssueById");
//    }
//
//    @Test
//    void testLogMethodEntryExitSuccess() throws Throwable {
//        when(methodSignature.getParameterNames()).thenReturn(new String[]{"id", "password"});
//        when(joinPoint.getArgs()).thenReturn(new Object[]{101L, "supersecret"});
//        when(joinPoint.proceed()).thenReturn(ResponseEntity.ok("SuccessPayload"));
//
//        Object result = loggingAspect.logMethodEntryExit(joinPoint);
//
//        assertNotNull(result);
//        assertTrue(result instanceof ResponseEntity<?>);
//        verify(joinPoint, times(1)).proceed();
//    }
//
//    @Test
//    void testLogMethodEntryExitException() throws Throwable {
//        when(methodSignature.getParameterNames()).thenReturn(new String[]{"id"});
//        when(joinPoint.getArgs()).thenReturn(new Object[]{999L});
//        when(joinPoint.proceed()).thenThrow(new IllegalArgumentException("Issue not found"));
//
//        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class, () -> {
//            loggingAspect.logMethodEntryExit(joinPoint);
//        });
//
//        assertEquals("Issue not found", thrown.getMessage());
//        verify(joinPoint, times(1)).proceed();
//    }
//}
