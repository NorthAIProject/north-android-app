# Retrofit builds the endpoint interfaces through a Proxy, which R8 cannot see. An interface whose every call is
# unreachable (wired ahead of the screen that uses it) loses its Retrofit-annotated methods, Retrofit's own `-if` rule
# stops matching, and R8 treats the interface as never instantiated: the cast of the proxy then throws at injection.
-keep,allowobfuscation interface com.fernandocorreia.khepri.core.api.endpoint.*
