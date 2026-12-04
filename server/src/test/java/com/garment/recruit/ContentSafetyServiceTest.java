package com.garment.recruit;

import com.garment.recruit.post.ContentSafetyService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ContentSafetyServiceTest {
    private final ContentSafetyService service = new ContentSafetyService();

    @Test
    void normalRecruitmentPasses() {
        assertTrue(service.check("招聘平车工", "计件工资，包吃住").passed());
    }

    @Test
    void depositRequestIsBlocked() {
        assertFalse(service.check("招聘", "入职前先交押金").passed());
    }

    @Test
    void negatedDepositWordingPasses() {
        assertTrue(service.check("招聘", "本厂不收取押金，欢迎实地看厂").passed());
    }

    @Test
    void illegalContentIsBlocked() {
        assertFalse(service.check("兼职", "网络赌博日结").passed());
    }
}
