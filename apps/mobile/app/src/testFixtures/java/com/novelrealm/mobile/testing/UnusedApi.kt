package com.novelrealm.mobile.testing

import java.lang.reflect.Proxy

inline fun <reified T : Any> unusedApi(): T {
    val type = T::class.java
    val proxy = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, _ ->
        throw AssertionError("Unexpected " + method.name)
    }

    return requireNotNull(type.cast(proxy))
}
