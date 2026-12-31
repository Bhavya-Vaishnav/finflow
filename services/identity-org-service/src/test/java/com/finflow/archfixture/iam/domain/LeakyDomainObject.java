package com.finflow.archfixture.iam.domain;

import com.finflow.archfixture.iam.infrastructure.IamAdapter;

/** Deliberate violation: domain depends on infrastructure. */
public class LeakyDomainObject {

    public IamAdapter adapter;
}
