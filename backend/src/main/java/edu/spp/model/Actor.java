package edu.spp.model;
public record Actor(long id, String role) { public boolean admin() { return "ADMIN".equals(role); } }
