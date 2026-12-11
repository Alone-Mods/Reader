package uy.kohesive.injekt.api

import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

interface InjektFactory {
    fun getInstance(forType: Type): Any
}

interface InjektScope : InjektFactory

abstract class FullTypeReference<T> {
    val type: Type
        get() {
            val superClass = javaClass.genericSuperclass as ParameterizedType
            return superClass.actualTypeArguments[0]
        }
}
