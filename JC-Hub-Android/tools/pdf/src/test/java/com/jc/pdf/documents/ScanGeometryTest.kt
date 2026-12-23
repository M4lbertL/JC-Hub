package com.jc.pdf.documents
import org.junit.Assert.*
import org.junit.Test
class ScanGeometryTest{
 @Test fun validAndSize(){val p=listOf(ScanGeometry.Point(0f,0f),ScanGeometry.Point(1f,0f),ScanGeometry.Point(1f,1f),ScanGeometry.Point(0f,1f));assertTrue(ScanGeometry.valid(p));assertEquals(1200 to 2400,ScanGeometry.outputSize(p,2000,4000))}
 @Test fun crossingRejected(){val p=listOf(ScanGeometry.Point(0f,0f),ScanGeometry.Point(1f,1f),ScanGeometry.Point(1f,0f),ScanGeometry.Point(0f,1f));assertFalse(ScanGeometry.valid(p))}
 @Test fun invalid(){assertFalse(ScanGeometry.valid(listOf(ScanGeometry.Point(Float.NaN,0f))))}
}
