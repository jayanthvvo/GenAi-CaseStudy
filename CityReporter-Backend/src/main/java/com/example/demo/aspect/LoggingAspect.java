//package com.example.demo.aspect;
//
//import org.aspectj.lang.ProceedingJoinPoint;
//import org.aspectj.lang.annotation.Around;
//import org.aspectj.lang.annotation.Aspect;
//import org.aspectj.lang.annotation.Pointcut;
//import org.aspectj.lang.reflect.MethodSignature;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.http.ResponseEntity;
//import org.springframework.stereotype.Component;
//import org.springframework.web.multipart.MultipartFile;
//
//import java.util.Collection;
//
//@Aspect
//@Component
//public class LoggingAspect {
//
//    private static final Logger log = LoggerFactory.getLogger(LoggingAspect.class);
//
//    /**
//     * Pointcut that matches all methods within the controller package.
//     */
//    @Pointcut("within(com.example.demo.controller..*)")
//    public void controllerMethods() {}
//
//    /**
//     * Pointcut that matches all methods within the service package.
//     */
//    @Pointcut("within(com.example.demo.service..*)")
//    public void serviceMethods() {}
//
//    /**
//     * Pointcut targeting both Controller and Service layers.
//     */
//    @Pointcut("controllerMethods() || serviceMethods()")
//    public void applicationMethods() {}
//
//    @Around("applicationMethods()")
//    public Object logMethodEntryExit(ProceedingJoinPoint joinPoint) throws Throwable {
//        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
//        String className = signature.getDeclaringType().getSimpleName();
//        String methodName = signature.getName();
//        String layer = signature.getDeclaringType().getPackageName().contains("controller") ? "CONTROLLER" : "SERVICE";
//
//        // Log Method Entry
//        String formattedArgs = formatArguments(joinPoint, signature);
//        log.info("==> [{}] ENTRY: {}.{}({})", layer, className, methodName, formattedArgs);
//
//        long startTime = System.currentTimeMillis();
//        try {
//            Object result = joinPoint.proceed();
//            long executionTime = System.currentTimeMillis() - startTime;
//
//            // Log Method Exit (Success)
//            String formattedResult = formatResult(result);
//            log.info("<== [{}] EXIT:  {}.{}() completed in {} ms | Result: {}",
//                    layer, className, methodName, executionTime, formattedResult);
//
//            return result;
//        } catch (Throwable ex) {
//            long executionTime = System.currentTimeMillis() - startTime;
//
//            // Log Method Exit (Exception)
//            log.error("<== [{}] EXIT:  {}.{}() threw {} after {} ms | Cause: {}",
//                    layer, className, methodName, ex.getClass().getSimpleName(), executionTime, ex.getMessage());
//
//            throw ex;
//        }
//    }
//
//    private String formatArguments(ProceedingJoinPoint joinPoint, MethodSignature signature) {
//        String[] paramNames = signature.getParameterNames();
//        Object[] args = joinPoint.getArgs();
//
//        if (args == null || args.length == 0) {
//            return "";
//        }
//
//        StringBuilder sb = new StringBuilder();
//        for (int i = 0; i < args.length; i++) {
//            if (i > 0) {
//                sb.append(", ");
//            }
//            String paramName = (paramNames != null && i < paramNames.length) ? paramNames[i] : "arg" + i;
//            Object val = args[i];
//
//            // Mask sensitive fields
//            String lowerName = paramName.toLowerCase();
//            if (lowerName.contains("password") || lowerName.contains("secret") || lowerName.contains("token")) {
//                sb.append(paramName).append("=******");
//            } else if (val == null) {
//                sb.append(paramName).append("=null");
//            } else if (val instanceof MultipartFile file) {
//                sb.append(paramName).append("=File(")
//                        .append(file.getOriginalFilename())
//                        .append(", ")
//                        .append(file.getSize())
//                        .append(" bytes)");
//            } else if (val instanceof byte[] bytes) {
//                sb.append(paramName).append("=byte[").append(bytes.length).append("]");
//            } else {
//                String strVal = val.toString();
//                if (strVal.length() > 120) {
//                    strVal = strVal.substring(0, 117) + "...";
//                }
//                sb.append(paramName).append("=").append(strVal);
//            }
//        }
//        return sb.toString();
//    }
//
//    private String formatResult(Object result) {
//        if (result == null) {
//            return "void/null";
//        }
//        if (result instanceof ResponseEntity<?> responseEntity) {
//            return "ResponseEntity(status=" + responseEntity.getStatusCode() + ", body=" +
//                    summarizeObject(responseEntity.getBody()) + ")";
//        }
//        if (result instanceof Collection<?> col) {
//            return "Collection(size=" + col.size() + ")";
//        }
//        return summarizeObject(result);
//    }
//
//    private String summarizeObject(Object obj) {
//        if (obj == null) {
//            return "null";
//        }
//        String str = obj.toString();
//        if (str.length() > 120) {
//            return str.substring(0, 117) + "...";
//        }
//        return str;
//    }
//}
