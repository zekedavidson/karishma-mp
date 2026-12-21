package edu.spp.service;
public class ApiException extends RuntimeException {
    public final int status;
    public final String code;
    public final Object details;
    public ApiException(int status,String code,String message) { this(status,code,message,null); }
    public ApiException(int status,String code,String message,Object details) { super(message); this.status=status; this.code=code; this.details=details; }
}
