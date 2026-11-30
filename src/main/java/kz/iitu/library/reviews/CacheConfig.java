package kz.iitu.library.reviews;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/** Lab 13, task 1: caching is switched on here, not on the application class. */
@Configuration(proxyBeanMethods = false)
@EnableCaching
class CacheConfig { }
