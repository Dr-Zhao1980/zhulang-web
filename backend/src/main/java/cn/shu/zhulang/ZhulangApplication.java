package cn.shu.zhulang;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("cn.shu.zhulang.modules.*.mapper")
public class ZhulangApplication {

    public static void main(String[] args) {
        SpringApplication.run(ZhulangApplication.class, args);
    }
}
