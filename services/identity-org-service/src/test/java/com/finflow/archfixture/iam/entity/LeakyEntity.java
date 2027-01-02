package com.finflow.archfixture.iam.entity;

import com.finflow.archfixture.iam.adapter.IamAdapter;

/** Deliberate violation: entity depends on adapter. */
public class LeakyEntity {

    public IamAdapter adapter;
}
