package com.demo.javaappcodex.batch;

interface ReportStepService {
	void run(long executionId) throws InterruptedException;
}
