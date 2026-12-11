package com.etducky.lamplight.data

/**
 * Marks a class that only holds values, with no logic of its own. Mutation testing skips it,
 * because changing what a plain stored value returns says nothing about the tests. A class with
 * any computed property or function is left unmarked so that logic is still tested.
 */
@Target(AnnotationTarget.CLASS)
annotation class DoNotMutate
