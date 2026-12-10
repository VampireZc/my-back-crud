package com.zc.mybackcrud.pojo;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@Data
@Builder
public class SessionVO implements Serializable {
    private String sessionId;
    private Integer empId;
    private String username;
    private String name;
    private String host;
    private Date startTime;
    private Date lastAccessTime;
}
